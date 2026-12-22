package com.twiggy.user;

import java.util.List;

public record UserView(Long id, String email, String name, String diet, List<String> allergens,
                       String city, String address, Integer defaultBudget) {

    public static UserView of(User u) {
        return new UserView(u.getId(), u.getEmail(), u.getName(), u.getDiet().code(), u.getAllergens(),
                u.getCity(), u.getAddress(), u.getDefaultBudget());
    }
}
