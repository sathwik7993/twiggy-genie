package com.twiggy.order;

import java.time.Instant;
import java.util.List;

public record OrderView(String orderId, String status, String restaurantId, String restaurantName,
                        List<Item> items, int total, String deliveryAddress, Instant placedAt,
                        int etaMinutes, Instant estimatedDeliveryAt, boolean cancellable,
                        List<OrderTimeline.Step> timeline, Instant cancelledAt, String cancelReason) {

    public record Item(String dishId, String name, int unitPrice, int quantity) {}
}
