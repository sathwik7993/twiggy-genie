package com.twiggy.catalog;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

@Component
public class CatalogSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CatalogSeeder.class);

    private final RestaurantRepository restaurants;
    private final DishRepository dishes;
    private final ObjectMapper json;

    public CatalogSeeder(RestaurantRepository restaurants, DishRepository dishes, ObjectMapper json) {
        this.restaurants = restaurants;
        this.dishes = dishes;
        this.json = json;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws IOException {
        // only seed an empty db, so restarts and redeploys are safe
        if (restaurants.count() > 0) {
            return;
        }
        List<RestaurantRow> restaurantRows = read("seed/restaurants.json", new TypeReference<>() {});
        List<DishRow> dishRows = read("seed/dishes.json", new TypeReference<>() {});

        restaurants.saveAll(restaurantRows.stream().map(RestaurantRow::toEntity).toList());
        dishes.saveAll(dishRows.stream().map(DishRow::toEntity).toList());
        log.info("Seeded {} restaurants and {} dishes", restaurantRows.size(), dishRows.size());
    }

    private <T> T read(String path, TypeReference<T> type) throws IOException {
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            return json.readValue(in, type);
        }
    }

    record RestaurantRow(String id, String name, String city, String cuisine, String description,
                         double lat, double lng, double rating,
                         @JsonProperty("open_hours") String openHours,
                         @JsonProperty("is_open") boolean isOpen,
                         @JsonProperty("price_band") int priceBand) {
        Restaurant toEntity() {
            return new Restaurant(id, name, city, cuisine, description, lat, lng, rating, openHours, isOpen, priceBand);
        }
    }

    record DishRow(String id,
                   @JsonProperty("restaurant_id") String restaurantId,
                   String name,
                   @JsonProperty("veg_type") String vegType,
                   @JsonProperty("jain_friendly") boolean jainFriendly,
                   @JsonProperty("spice_level") int spiceLevel,
                   List<String> allergens,
                   int price,
                   @JsonProperty("prep_minutes") int prepMinutes,
                   double rating) {
        Dish toEntity() {
            return new Dish(id, restaurantId, name, VegType.fromCode(vegType), jainFriendly,
                    spiceLevel, allergens, price, prepMinutes, rating);
        }
    }
}
