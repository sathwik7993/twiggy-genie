package com.twiggy.order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "order_previews")
public class OrderPreview {

    @Id
    @Column(name = "confirmation_id")
    private String confirmationId;
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "restaurant_id")
    private String restaurantId;
    @Column(name = "cart_hash")
    private String cartHash;
    private int total;
    @Column(name = "high_value")
    private boolean highValue;
    @Column(name = "created_at")
    private Instant createdAt;
    @Column(name = "expires_at")
    private Instant expiresAt;
    @Column(name = "used_at")
    private Instant usedAt;

    protected OrderPreview() {}

    public OrderPreview(String confirmationId, Long userId, String restaurantId, String cartHash, int total,
                        boolean highValue, Instant createdAt, Instant expiresAt) {
        this.confirmationId = confirmationId;
        this.userId = userId;
        this.restaurantId = restaurantId;
        this.cartHash = cartHash;
        this.total = total;
        this.highValue = highValue;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    public String getConfirmationId() { return confirmationId; }
    public Long getUserId() { return userId; }
    public String getRestaurantId() { return restaurantId; }
    public String getCartHash() { return cartHash; }
    public int getTotal() { return total; }
    public boolean isHighValue() { return highValue; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getUsedAt() { return usedAt; }
}
