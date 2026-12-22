package com.twiggy.cart;

import com.twiggy.catalog.CatalogService;
import com.twiggy.catalog.Dish;
import com.twiggy.catalog.Restaurant;
import com.twiggy.common.ApiException;
import com.twiggy.common.Geo;
import com.twiggy.guardrail.FoodSafety;
import com.twiggy.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@Transactional
public class CartService {

    public static final int MAX_QUANTITY_PER_DISH = 25;

    private final CartRepository carts;
    private final CatalogService catalog;
    private final FoodSafety safety;

    public CartService(CartRepository carts, CatalogService catalog, FoodSafety safety) {
        this.carts = carts;
        this.catalog = catalog;
        this.safety = safety;
    }

    // Every rule for "can this go in the cart" lives here, in this order.
    public CartView add(User user, String dishId, int quantity, boolean replaceCart) {
        checkQuantity(quantity);
        Dish dish = catalog.dish(dishId);
        Restaurant restaurant = catalog.restaurant(dish.getRestaurantId());

        if (!restaurant.isOpen()) {
            throw ApiException.rejected("RESTAURANT_CLOSED", restaurant.getName() + " is closed right now",
                    Map.of("restaurant_id", restaurant.getId()));
        }
        if (!restaurant.getCity().equalsIgnoreCase(user.getCity())) {
            throw ApiException.rejected("OUT_OF_DELIVERY_AREA",
                    restaurant.getName() + " is in " + restaurant.getCity() + ", you are in " + user.getCity(),
                    Map.of("restaurant_id", restaurant.getId()));
        }
        safety.requireSafe(user, dish); // diet + allergens, never skipped

        Cart cart = cartOf(user);
        if (!cart.isEmpty() && !restaurant.getId().equals(cart.getRestaurantId())) {
            if (!replaceCart) {
                throw ApiException.conflict("CART_RESTAURANT_CONFLICT",
                        "Your cart has items from another restaurant. Pass replace_cart=true to empty it first.",
                        Map.of("cart_restaurant_id", cart.getRestaurantId(), "new_restaurant_id", restaurant.getId()));
            }
            cart.clear();
        }
        int newQuantity = cart.find(dish.getId()).map(CartItem::getQuantity).orElse(0) + quantity;
        checkQuantity(newQuantity);
        cart.addItem(restaurant.getId(), dish.getId(), quantity);
        return view(user, cart);
    }

    // sets the quantity of a dish already in the cart; 0 removes it
    public CartView setQuantity(User user, String dishId, int quantity) {
        Cart cart = cartOf(user);
        Dish dish = catalog.dish(dishId);
        CartItem item = cart.find(dish.getId())
                .orElseThrow(() -> ApiException.notFound("ITEM_NOT_IN_CART", dish.getName() + " is not in your cart"));
        if (quantity == 0) {
            cart.remove(dish.getId());
        } else {
            checkQuantity(quantity);
            item.setQuantity(quantity);
        }
        return view(user, cart);
    }

    public CartView clear(User user) {
        Cart cart = cartOf(user);
        cart.clear();
        return view(user, cart);
    }

    @Transactional(readOnly = true)
    public CartView view(User user) {
        return carts.findByUserId(user.getId())
                .map(c -> view(user, c))
                .orElseGet(() -> new CartView(null, null, List.of(), 0, 0, 0, null, user.getDefaultBudget(), false));
    }

    public Cart cartOf(User user) {
        return carts.findByUserId(user.getId()).orElseGet(() -> carts.save(new Cart(user.getId())));
    }

    CartView view(User user, Cart cart) {
        if (cart.isEmpty()) {
            return new CartView(null, null, List.of(), 0, 0, 0, null, user.getDefaultBudget(), false);
        }
        Restaurant restaurant = catalog.restaurant(cart.getRestaurantId());
        List<CartView.Line> lines = new ArrayList<>();
        int subtotal = 0;
        int count = 0;
        int slowestPrep = 0;
        for (CartItem item : cart.getItems()) {
            Dish dish = catalog.dish(item.getDishId());
            int lineTotal = dish.getPrice() * item.getQuantity();
            lines.add(new CartView.Line(dish.getId(), dish.getName(), dish.getPrice(), item.getQuantity(), lineTotal));
            subtotal += lineTotal;
            count += item.getQuantity();
            slowestPrep = Math.max(slowestPrep, dish.getPrepMinutes());
        }
        int eta = Geo.etaMinutes(slowestPrep, catalog.distanceKm(user, restaurant));
        Integer budget = user.getDefaultBudget();
        // no delivery fee or taxes in this version, so total == subtotal
        return new CartView(restaurant.getId(), restaurant.getName(), lines, count, subtotal, subtotal, eta,
                budget, budget != null && subtotal > budget);
    }

    private static void checkQuantity(int quantity) {
        if (quantity < 1 || quantity > MAX_QUANTITY_PER_DISH) {
            throw ApiException.badRequest("INVALID_QUANTITY",
                    "Quantity must be between 1 and " + MAX_QUANTITY_PER_DISH);
        }
    }
}
