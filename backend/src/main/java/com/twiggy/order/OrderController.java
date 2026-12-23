package com.twiggy.order;

import com.twiggy.user.UserService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orders;
    private final UserService users;

    public OrderController(OrderService orders, UserService users) {
        this.orders = orders;
        this.users = users;
    }

    public record PlaceRequest(String confirmationId, Boolean confirmHighValue) {}

    public record CancelRequest(String reason) {}

    @PostMapping("/preview")
    public PreviewView preview(@AuthenticationPrincipal Long userId) {
        return orders.preview(users.get(userId));
    }

    @PostMapping
    public OrderView place(@AuthenticationPrincipal Long userId, @RequestBody PlaceRequest r) {
        return orders.place(users.get(userId), r.confirmationId(), Boolean.TRUE.equals(r.confirmHighValue()));
    }

    @GetMapping
    public List<OrderView> recent(@AuthenticationPrincipal Long userId) {
        return orders.recent(users.get(userId));
    }

    @GetMapping("/{id}")
    public OrderView track(@AuthenticationPrincipal Long userId, @PathVariable String id) {
        return orders.track(users.get(userId), id);
    }

    @PostMapping("/{id}/cancel")
    public OrderView cancel(@AuthenticationPrincipal Long userId, @PathVariable String id,
                            @RequestBody(required = false) CancelRequest r) {
        return orders.cancel(users.get(userId), id, r == null ? null : r.reason());
    }
}
