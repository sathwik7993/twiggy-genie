package com.twiggy.order;

import com.twiggy.cart.CartView;

import java.time.Instant;
import java.util.List;

public record PreviewView(String confirmationId, Instant expiresAt, long expiresInSeconds,
                          String restaurantId, String restaurantName, List<CartView.Line> items, int total,
                          int etaMinutes, String deliveryAddress, boolean requiresHighValueConfirmation,
                          Integer budget, boolean overBudget, String nextStep) {}
