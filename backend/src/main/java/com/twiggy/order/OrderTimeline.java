package com.twiggy.order;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

// The "simulator". Status is not stored, it is worked out from how long ago the order was
// placed. No background job, nothing to get stuck, and it survives restarts.
//
//   0 min           PLACED
//   1 min           ACCEPTED
//   3 min           PREPARING
//   3 + prep        OUT_FOR_DELIVERY
//   eta             DELIVERED
public final class OrderTimeline {

    static final int ACCEPT_AFTER_MIN = 1;
    static final int START_COOKING_AFTER_MIN = 3;

    public record Step(String status, Instant at, boolean reached) {}

    private OrderTimeline() {}

    // timeScale 1 = real time; 10 = ten times faster (handy for demos)
    public static OrderStatus statusAt(Order order, Instant now, double timeScale) {
        if (order.getCancelledAt() != null) return OrderStatus.CANCELLED;
        double minutes = Duration.between(order.getPlacedAt(), now).toMillis() / 60000.0 * timeScale;
        if (minutes < ACCEPT_AFTER_MIN) return OrderStatus.PLACED;
        if (minutes < START_COOKING_AFTER_MIN) return OrderStatus.ACCEPTED;
        if (minutes < START_COOKING_AFTER_MIN + order.getPrepMinutes()) return OrderStatus.PREPARING;
        if (minutes < order.getEtaMinutes()) return OrderStatus.OUT_FOR_DELIVERY;
        return OrderStatus.DELIVERED;
    }

    public static List<Step> steps(Order order, Instant now, double timeScale) {
        int[] offsets = {0, ACCEPT_AFTER_MIN, START_COOKING_AFTER_MIN,
                START_COOKING_AFTER_MIN + order.getPrepMinutes(), order.getEtaMinutes()};
        OrderStatus[] statuses = {OrderStatus.PLACED, OrderStatus.ACCEPTED, OrderStatus.PREPARING,
                OrderStatus.OUT_FOR_DELIVERY, OrderStatus.DELIVERED};
        OrderStatus current = statusAt(order, now, timeScale);
        List<Step> steps = new ArrayList<>();
        for (int i = 0; i < statuses.length; i++) {
            Instant at = order.getPlacedAt().plusMillis((long) (offsets[i] * 60000 / timeScale));
            boolean reached = current != OrderStatus.CANCELLED && current.ordinal() >= statuses[i].ordinal();
            steps.add(new Step(statuses[i].name(), at, reached));
        }
        return steps;
    }

    public static Instant deliveryAt(Order order, double timeScale) {
        return order.getPlacedAt().plusMillis((long) (order.getEtaMinutes() * 60000 / timeScale));
    }
}
