package com.twiggy.catalog;

import java.util.List;

public record DishView(String id, String restaurantId, String name, int price, String vegType,
                       boolean jainFriendly, int spiceLevel, List<String> allergens, int prepMinutes,
                       int etaMinutes, double rating, boolean allowedForYou, List<String> blockedReasons) {}
