package com.twiggy.cart;

import com.twiggy.user.UserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// The user always comes from the token, never from the request body, so one user
// can never read or change another user's cart.
@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService carts;
    private final UserService users;

    public CartController(CartService carts, UserService users) {
        this.carts = carts;
        this.users = users;
    }

    public record AddRequest(@NotBlank String dishId, Integer quantity, Boolean replaceCart) {}

    public record QuantityRequest(int quantity) {}

    @GetMapping
    public CartView view(@AuthenticationPrincipal Long userId) {
        return carts.view(users.get(userId));
    }

    @PostMapping("/items")
    public CartView add(@AuthenticationPrincipal Long userId, @Valid @RequestBody AddRequest r) {
        int quantity = r.quantity() == null ? 1 : r.quantity();
        return carts.add(users.get(userId), r.dishId(), quantity, Boolean.TRUE.equals(r.replaceCart()));
    }

    @PatchMapping("/items/{dishId}")
    public CartView setQuantity(@AuthenticationPrincipal Long userId, @PathVariable String dishId,
                                @RequestBody QuantityRequest r) {
        return carts.setQuantity(users.get(userId), dishId, r.quantity());
    }

    @DeleteMapping
    public CartView clear(@AuthenticationPrincipal Long userId) {
        return carts.clear(users.get(userId));
    }
}
