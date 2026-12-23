package com.twiggy.order;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class OrderTimelineTest {

    private final Instant placed = Instant.parse("2026-12-23T12:00:00Z");

    // prep 15 min, eta 35 min
    private Order order() {
        return new Order("TWGTEST0001", 1L, "R001", "cnf_x", 343, "addr", 0, 0, 15, 35, placed);
    }

    private OrderStatus at(int minutes) {
        return OrderTimeline.statusAt(order(), placed.plusSeconds(minutes * 60L), 1);
    }

    @Test
    void walksThroughEveryStatusInOrder() {
        assertThat(at(0)).isEqualTo(OrderStatus.PLACED);
        assertThat(at(1)).isEqualTo(OrderStatus.ACCEPTED);
        assertThat(at(3)).isEqualTo(OrderStatus.PREPARING);
        assertThat(at(17)).isEqualTo(OrderStatus.PREPARING);
        assertThat(at(18)).isEqualTo(OrderStatus.OUT_FOR_DELIVERY);
        assertThat(at(35)).isEqualTo(OrderStatus.DELIVERED);
        assertThat(at(500)).isEqualTo(OrderStatus.DELIVERED);
    }

    @Test
    void timeScaleSpeedsItUp() {
        // 3.5 real minutes at 10x = 35 simulated minutes
        assertThat(OrderTimeline.statusAt(order(), placed.plusSeconds(210), 10)).isEqualTo(OrderStatus.DELIVERED);
    }

    @Test
    void cancelledWins() {
        Order order = order();
        order.cancel(placed.plusSeconds(30), "changed my mind");
        assertThat(OrderTimeline.statusAt(order, placed.plusSeconds(3600), 1)).isEqualTo(OrderStatus.CANCELLED);
        assertThat(OrderTimeline.steps(order, placed.plusSeconds(3600), 1)).noneMatch(OrderTimeline.Step::reached);
    }

    @Test
    void onlyEarlyStatusesCanBeCancelled() {
        assertThat(OrderStatus.PLACED.isCancellable()).isTrue();
        assertThat(OrderStatus.ACCEPTED.isCancellable()).isTrue();
        assertThat(OrderStatus.PREPARING.isCancellable()).isFalse();
        assertThat(OrderStatus.DELIVERED.isCancellable()).isFalse();
    }
}
