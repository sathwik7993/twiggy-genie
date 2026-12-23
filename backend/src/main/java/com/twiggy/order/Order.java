package com.twiggy.order;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders")
public class Order {

    @Id
    private String id;
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "restaurant_id")
    private String restaurantId;
    @Column(name = "confirmation_id")
    private String confirmationId;
    private int total;
    @Column(name = "delivery_address")
    private String deliveryAddress;
    @Column(name = "delivery_lat")
    private double deliveryLat;
    @Column(name = "delivery_lng")
    private double deliveryLng;
    @Column(name = "prep_minutes")
    private int prepMinutes;
    @Column(name = "eta_minutes")
    private int etaMinutes;
    @Column(name = "placed_at")
    private Instant placedAt;
    @Column(name = "cancelled_at")
    private Instant cancelledAt;
    @Column(name = "cancel_reason")
    private String cancelReason;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    @OrderBy("id")
    private List<OrderItem> items = new ArrayList<>();

    protected Order() {}

    public Order(String id, Long userId, String restaurantId, String confirmationId, int total,
                 String deliveryAddress, double deliveryLat, double deliveryLng,
                 int prepMinutes, int etaMinutes, Instant placedAt) {
        this.id = id;
        this.userId = userId;
        this.restaurantId = restaurantId;
        this.confirmationId = confirmationId;
        this.total = total;
        this.deliveryAddress = deliveryAddress;
        this.deliveryLat = deliveryLat;
        this.deliveryLng = deliveryLng;
        this.prepMinutes = prepMinutes;
        this.etaMinutes = etaMinutes;
        this.placedAt = placedAt;
    }

    void addItem(String dishId, String name, int unitPrice, int quantity) {
        items.add(new OrderItem(this, dishId, name, unitPrice, quantity));
    }

    void cancel(Instant at, String reason) {
        this.cancelledAt = at;
        this.cancelReason = reason;
    }

    public String getId() { return id; }
    public Long getUserId() { return userId; }
    public String getRestaurantId() { return restaurantId; }
    public String getConfirmationId() { return confirmationId; }
    public int getTotal() { return total; }
    public String getDeliveryAddress() { return deliveryAddress; }
    public int getPrepMinutes() { return prepMinutes; }
    public int getEtaMinutes() { return etaMinutes; }
    public Instant getPlacedAt() { return placedAt; }
    public Instant getCancelledAt() { return cancelledAt; }
    public String getCancelReason() { return cancelReason; }
    public List<OrderItem> getItems() { return items; }
}
