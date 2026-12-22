package com.twiggy.catalog;

import java.util.List;

// description is already cleaned by InjectionDetector; descriptionFlagged tells the
// client that something was removed
public record RestaurantView(String id, String name, String city, String cuisine, String description,
                             boolean descriptionFlagged, double rating, boolean isOpen, String openHours,
                             int priceBand, double distanceKm, int etaMinutes,
                             List<DishView> dishes, int hiddenForYourProfile) {}
