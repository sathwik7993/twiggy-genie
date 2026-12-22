package com.twiggy.cart;

import java.util.List;

public record CartView(String restaurantId, String restaurantName, List<Line> items, int itemCount,
                       int subtotal, int total, Integer etaMinutes, Integer budget, boolean overBudget) {

    public record Line(String dishId, String name, int unitPrice, int quantity, int lineTotal) {}
}
