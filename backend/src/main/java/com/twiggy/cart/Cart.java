package com.twiggy.cart;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Entity
@Table(name = "carts")
public class Cart {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "restaurant_id")
    private String restaurantId;
    @Column(name = "updated_at")
    private Instant updatedAt;

    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<CartItem> items = new ArrayList<>();

    protected Cart() {}

    public Cart(Long userId) {
        this.userId = userId;
        this.updatedAt = Instant.now();
    }

    public Optional<CartItem> find(String dishId) {
        return items.stream().filter(i -> i.getDishId().equals(dishId)).findFirst();
    }

    void addItem(String restaurantId, String dishId, int quantity) {
        this.restaurantId = restaurantId;
        find(dishId).ifPresentOrElse(
                i -> i.setQuantity(i.getQuantity() + quantity),
                () -> items.add(new CartItem(this, dishId, quantity)));
        touch();
    }

    void remove(String dishId) {
        items.removeIf(i -> i.getDishId().equals(dishId));
        if (items.isEmpty()) restaurantId = null;
        touch();
    }

    void clear() {
        items.clear();
        restaurantId = null;
        touch();
    }

    private void touch() {
        updatedAt = Instant.now();
    }

    public boolean isEmpty() { return items.isEmpty(); }
    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getRestaurantId() { return restaurantId; }
    public Instant getUpdatedAt() { return updatedAt; }
    public List<CartItem> getItems() { return items; }
}
