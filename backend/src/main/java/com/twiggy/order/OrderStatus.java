package com.twiggy.order;

public enum OrderStatus {
    PLACED, ACCEPTED, PREPARING, OUT_FOR_DELIVERY, DELIVERED, CANCELLED;

    public boolean isCancellable() {
        // once the kitchen starts cooking we cannot take it back
        return this == PLACED || this == ACCEPTED;
    }
}
