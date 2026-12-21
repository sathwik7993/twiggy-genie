package com.twiggy.catalog;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface DishRepository extends JpaRepository<Dish, String> {

    List<Dish> findByRestaurantIdOrderById(String restaurantId);

    List<Dish> findByRestaurantIdIn(Collection<String> restaurantIds);
}
