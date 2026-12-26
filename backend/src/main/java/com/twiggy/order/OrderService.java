package com.twiggy.order;

import com.twiggy.cart.Cart;
import com.twiggy.cart.CartItem;
import com.twiggy.cart.CartService;
import com.twiggy.cart.CartView;
import com.twiggy.catalog.CatalogService;
import com.twiggy.catalog.Dish;
import com.twiggy.catalog.Restaurant;
import com.twiggy.common.ApiException;
import com.twiggy.common.Geo;
import com.twiggy.guardrail.FoodSafety;
import com.twiggy.user.User;
import com.twiggy.user.UserService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional
public class OrderService {

    // "asks again above ₹2,000"
    public static final int HIGH_VALUE_THRESHOLD = 2000;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ORDER_ID_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final OrderPreviewRepository previews;
    private final OrderRepository orders;
    private final CartService carts;
    private final UserService users;
    private final CatalogService catalog;
    private final FoodSafety safety;
    private final Clock clock;
    private final Duration previewTtl;
    private final double timeScale;

    public OrderService(OrderPreviewRepository previews, OrderRepository orders, CartService carts,
                        CatalogService catalog, FoodSafety safety, Clock clock, UserService users,
                        @Value("${twiggy.orders.preview-ttl-minutes:10}") int previewTtlMinutes,
                        @Value("${twiggy.orders.time-scale:1}") double timeScale) {
        this.previews = previews;
        this.orders = orders;
        this.carts = carts;
        this.users = users;
        this.catalog = catalog;
        this.safety = safety;
        this.clock = clock;
        this.previewTtl = Duration.ofMinutes(previewTtlMinutes);
        this.timeScale = timeScale;
    }

    // Step 1 of 2. Checks everything, freezes the cart with a hash, and hands out a
    // short-lived confirmation id. Nothing is ordered yet.
    public PreviewView preview(long userId) {
        User user = users.lockForUpdate(userId);
        Cart cart = carts.cartOf(user);
        if (cart.isEmpty()) {
            throw ApiException.rejected("CART_EMPTY", "Your cart is empty, add something first", null);
        }
        recheckCart(user, cart);
        CartView view = carts.view(user);

        Instant now = Instant.now(clock);
        boolean highValue = view.total() > HIGH_VALUE_THRESHOLD;
        String confirmationId = "cnf_" + randomToken(18);
        previews.save(new OrderPreview(confirmationId, user.getId(), cart.getRestaurantId(), cartHash(user, cart),
                view.total(), highValue, now, now.plus(previewTtl)));

        String nextStep = highValue
                ? "Total is above ₹" + HIGH_VALUE_THRESHOLD + ". Show this to the user and ask them to confirm the amount a second time, then call place_order with confirm_high_value=true."
                : "Show this preview to the user. Only after they clearly say yes, call place_order with this confirmation_id.";
        return new PreviewView(confirmationId, now.plus(previewTtl), previewTtl.toSeconds(),
                view.restaurantId(), view.restaurantName(), view.items(), view.total(), view.etaMinutes(),
                user.getAddress(), highValue, view.budget(), view.overBudget(), nextStep);
    }

    // Step 2 of 2. Refuses unless the confirmation id is this user's, unused, unexpired,
    // and the cart is exactly what was previewed.
    public OrderView place(long userId, String confirmationId, boolean confirmHighValue) {
        if (confirmationId == null || confirmationId.isBlank()) {
            throw ApiException.badRequest("CONFIRMATION_REQUIRED", "Call preview_order first and pass its confirmation_id");
        }
        User user = users.lockForUpdate(userId);
        Instant now = Instant.now(clock);
        // another user's id gives the same answer as an unknown id
        OrderPreview preview = previews.findByConfirmationIdAndUserId(confirmationId.trim(), user.getId())
                .orElseThrow(() -> ApiException.notFound("CONFIRMATION_NOT_FOUND",
                        "Unknown confirmation_id. Call preview_order to get a new one."));

        if (preview.getUsedAt() != null) {
            String orderId = orders.findByConfirmationId(preview.getConfirmationId()).map(Order::getId).orElse(null);
            throw ApiException.conflict("CONFIRMATION_ALREADY_USED", "This confirmation was already used to place an order",
                    orderId == null ? Map.of() : Map.of("order_id", orderId));
        }
        if (preview.isExpired(now)) {
            throw ApiException.rejected("CONFIRMATION_EXPIRED", "This confirmation expired, call preview_order again",
                    Map.of("expired_at", preview.getExpiresAt().toString()));
        }
        Cart cart = carts.cartOf(user);
        if (cart.isEmpty() || !cartHash(user, cart).equals(preview.getCartHash())) {
            throw ApiException.conflict("CART_CHANGED", "Cart or delivery details changed. Review the order again.", null);
        }
        if (preview.isHighValue() && !confirmHighValue) {
            throw ApiException.rejected("HIGH_VALUE_CONFIRMATION_REQUIRED",
                    "Total ₹" + preview.getTotal() + " is above ₹" + HIGH_VALUE_THRESHOLD
                            + ". Ask the user to confirm the amount again, then retry with confirm_high_value=true.",
                    Map.of("total", preview.getTotal()));
        }
        recheckCart(user, cart); // the restaurant may have closed or the profile changed since preview

        if (previews.claim(preview.getConfirmationId(), now) != 1) {
            throw ApiException.conflict("CONFIRMATION_ALREADY_USED", "This confirmation was already used", null);
        }
        Order order = createOrder(user, cart, preview, now);
        carts.clear(userId);
        return view(order, now);
    }

    @Transactional(readOnly = true)
    public OrderView track(User user, String orderId) {
        return view(owned(user, orderId), Instant.now(clock));
    }

    public OrderView cancel(User user, String orderId, String reason) {
        Order order = owned(user, orderId);
        Instant now = Instant.now(clock);
        OrderStatus status = OrderTimeline.statusAt(order, now, timeScale);
        if (!status.isCancellable()) {
            throw ApiException.rejected("ORDER_NOT_CANCELLABLE",
                    "Order is " + status + ", it can only be cancelled before the kitchen starts preparing it",
                    Map.of("status", status.name()));
        }
        order.cancel(now, reason == null || reason.isBlank() ? "Cancelled by user" : reason.trim());
        return view(order, now);
    }

    @Transactional(readOnly = true)
    public List<OrderView> recent(User user) {
        Instant now = Instant.now(clock);
        return orders.findTop10ByUserIdOrderByPlacedAtDesc(user.getId()).stream().map(o -> view(o, now)).toList();
    }

    private Order owned(User user, String orderId) {
        String id = orderId == null ? "" : orderId.trim().toUpperCase();
        return orders.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> ApiException.notFound("ORDER_NOT_FOUND", "No order " + orderId + " on your account"));
    }

    private void recheckCart(User user, Cart cart) {
        catalog.requireDelivery(user, cart.getRestaurantId());
        for (CartItem item : cart.getItems()) {
            safety.requireSafe(user, catalog.dish(item.getDishId()));
        }
    }

    private Order createOrder(User user, Cart cart, OrderPreview preview, Instant now) {
        Restaurant restaurant = catalog.restaurant(cart.getRestaurantId());
        int slowestPrep = 0;
        for (CartItem item : cart.getItems()) {
            slowestPrep = Math.max(slowestPrep, catalog.dish(item.getDishId()).getPrepMinutes());
        }
        int eta = Geo.etaMinutes(slowestPrep, catalog.distanceKm(user, restaurant));
        Order order = new Order(newOrderId(), user.getId(), restaurant.getId(), preview.getConfirmationId(),
                preview.getTotal(), user.getAddress(), user.getLat(), user.getLng(), slowestPrep, eta, now);
        for (CartItem item : cart.getItems()) {
            Dish dish = catalog.dish(item.getDishId());
            order.addItem(dish.getId(), dish.getName(), dish.getPrice(), item.getQuantity());
        }
        return orders.save(order);
    }

    private OrderView view(Order order, Instant now) {
        OrderStatus status = OrderTimeline.statusAt(order, now, timeScale);
        String restaurantName = catalog.restaurant(order.getRestaurantId()).getName();
        List<OrderView.Item> items = order.getItems().stream()
                .map(i -> new OrderView.Item(i.getDishId(), i.getName(), i.getUnitPrice(), i.getQuantity())).toList();
        return new OrderView(order.getId(), status.name(), order.getRestaurantId(), restaurantName, items,
                order.getTotal(), order.getDeliveryAddress(), order.getPlacedAt(), order.getEtaMinutes(),
                OrderTimeline.deliveryAt(order, timeScale), status.isCancellable(),
                OrderTimeline.steps(order, now, timeScale), order.getCancelledAt(), order.getCancelReason());
    }

    // Bind approval to the priced lines and destination. A new cart with identical
    // dishes gets new line ids, so a second preview cannot buy those dishes again.
    private String cartHash(User user, Cart cart) {
        String canonical = cart.getRestaurantId() + "|" + cart.getItems().stream()
                .sorted(Comparator.comparing(CartItem::getDishId))
                .map(i -> i.getId() + ":" + i.getDishId() + ":" + i.getQuantity()
                        + ":" + catalog.dish(i.getDishId()).getPrice())
                .collect(Collectors.joining(",")) + "|" + user.getCity() + "|" + user.getLat()
                + "|" + user.getLng() + "|" + user.getAddress();
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String newOrderId() {
        StringBuilder sb = new StringBuilder("TWG");
        for (int i = 0; i < 8; i++) sb.append(ORDER_ID_CHARS.charAt(RANDOM.nextInt(ORDER_ID_CHARS.length())));
        return sb.toString();
    }

    private static String randomToken(int bytes) {
        byte[] b = new byte[bytes];
        RANDOM.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }
}
