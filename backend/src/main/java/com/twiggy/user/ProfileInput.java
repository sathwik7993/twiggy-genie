package com.twiggy.user;

import java.util.List;

// what any caller (signup, profile edit, eval token) may set on a profile
public record ProfileInput(String diet, List<String> allergens, String city, String address,
                           Double lat, Double lng, Integer defaultBudget) {}
