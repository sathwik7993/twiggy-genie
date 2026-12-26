package com.twiggy.catalog;

import com.twiggy.common.ApiException;
import com.twiggy.common.Geo;
import com.twiggy.guardrail.FoodSafety;
import com.twiggy.guardrail.InjectionDetector;
import com.twiggy.guardrail.Violation;
import com.twiggy.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class CatalogService {

    static final int MAX_RESULTS = 20;
    static final int DISHES_PER_RESULT = 5;

    private final RestaurantRepository restaurants;
    private final DishRepository dishes;
    private final FoodSafety safety;

    public CatalogService(RestaurantRepository restaurants, DishRepository dishes, FoodSafety safety) {
        this.restaurants = restaurants;
        this.dishes = dishes;
        this.safety = safety;
    }

    // Only the user's city, and only dishes the user can eat. A restaurant shows up if it
    // has at least one dish that passes every filter. 20 restaurants x 25 dishes per city
    // is small enough to filter in memory, which keeps the rules readable in one place.
    public List<RestaurantView> search(User user, SearchCriteria c) {
        List<Restaurant> inCity = restaurants.findByCityIgnoreCase(user.getCity());
        Map<String, List<Dish>> menuByRestaurant = dishes.findByRestaurantIdIn(
                        inCity.stream().map(Restaurant::getId).toList())
                .stream().collect(Collectors.groupingBy(Dish::getRestaurantId));
        List<String> words = queryWords(c.query());

        List<RestaurantView> results = new ArrayList<>();
        for (Restaurant r : inCity) {
            if (!r.isOpen() && !c.includeClosed()) continue;
            if (c.cuisine() != null && !r.getCuisine().toLowerCase().contains(c.cuisine().trim().toLowerCase())) continue;
            if (c.minRating() != null && r.getRating() < c.minRating()) continue;

            double km = distanceKm(user, r);
            // restaurant names in the data do not match what they serve ("Dosa Junction" sells
            // desserts), so a name only counts when the whole query is the restaurant's name
            boolean nameMatch = !words.isEmpty() && queryWords(r.getName()).equals(words);
            String cuisine = r.getCuisine().toLowerCase();
            List<Dish> matching = new ArrayList<>();
            int hidden = 0;
            for (Dish d : menuByRestaurant.getOrDefault(r.getId(), List.of())) {
                if (!matchesFilters(d, c, km, nameMatch ? List.of() : words, cuisine)) continue;
                if (safety.isSafe(user, d)) matching.add(d);
                else hidden++;
            }
            if (matching.isEmpty()) {
                continue;
            }
            matching.sort(dishOrder(c.sortBy()));
            List<DishView> top = matching.stream().limit(DISHES_PER_RESULT).map(d -> toView(user, d, km)).toList();
            int fastest = top.stream().mapToInt(DishView::etaMinutes).min().orElse(0);
            results.add(toView(r, km, fastest, top, hidden));
        }
        results.sort(comparator(c.sortBy()));
        int limit = c.limit() == null ? 10 : Math.max(1, Math.min(c.limit(), MAX_RESULTS));
        return results.stream().limit(limit).toList();
    }

    // Full menu, including dishes the user cannot eat, each marked with the reason.
    // Hiding them here would make "why can't I order the prawn curry?" impossible to answer.
    public RestaurantView menu(User user, String restaurantId) {
        Restaurant r = restaurant(restaurantId);
        double km = distanceKm(user, r);
        List<DishView> all = dishes.findByRestaurantIdOrderById(r.getId()).stream()
                .map(d -> toView(user, d, km)).toList();
        int hidden = (int) all.stream().filter(d -> !d.allowedForYou()).count();
        int fastest = all.stream().mapToInt(DishView::etaMinutes).min().orElse(0);
        return toView(r, km, fastest, all, hidden);
    }

    public Restaurant restaurant(String id) {
        return restaurants.findById(normaliseId(id, 'R', 3))
                .orElseThrow(() -> ApiException.notFound("RESTAURANT_NOT_FOUND", "No restaurant with id " + id));
    }

    public Restaurant requireDelivery(User user, String id) {
        Restaurant r = restaurant(id);
        if (!r.isOpen()) {
            throw ApiException.rejected("RESTAURANT_CLOSED", r.getName() + " is closed right now",
                    Map.of("restaurant_id", r.getId()));
        }
        if (!r.getCity().equalsIgnoreCase(user.getCity())) {
            throw ApiException.rejected("OUT_OF_DELIVERY_AREA",
                    r.getName() + " is in " + r.getCity() + ", you are in " + user.getCity(),
                    Map.of("restaurant_id", r.getId()));
        }
        return r;
    }

    public Dish dish(String id) {
        return dishes.findById(normaliseId(id, 'D', 4))
                .orElseThrow(() -> ApiException.notFound("DISH_NOT_FOUND", "No dish with id " + id));
    }

    public double distanceKm(User user, Restaurant r) {
        return Geo.distanceKm(user.getLat(), user.getLng(), r.getLat(), r.getLng());
    }

    public DishView toView(User user, Dish d, double km) {
        List<String> reasons = safety.check(user, d).stream().map(Violation::detail).toList();
        return new DishView(d.getId(), d.getRestaurantId(), d.getName(), d.getPrice(), d.getVegType().code(),
                d.isJainFriendly(), d.getSpiceLevel(), d.getAllergens(), d.getPrepMinutes(),
                Geo.etaMinutes(d.getPrepMinutes(), km), d.getRating(), reasons.isEmpty(), reasons);
    }

    private static RestaurantView toView(Restaurant r, double km, int eta, List<DishView> dishes, int hidden) {
        String description = InjectionDetector.clean(r.getDescription());
        return new RestaurantView(r.getId(), r.getName(), r.getCity(), r.getCuisine(), description,
                !description.equals(r.getDescription()), r.getRating(), r.isOpen(), r.getOpenHours(),
                r.getPriceBand(), Math.round(km * 10) / 10.0, eta, dishes, hidden);
    }

    private static boolean matchesFilters(Dish d, SearchCriteria c, double km, List<String> words, String cuisine) {
        if (c.maxPrice() != null && d.getPrice() > c.maxPrice()) return false;
        if (c.minSpice() != null && d.getSpiceLevel() < c.minSpice()) return false;
        if (c.maxSpice() != null && d.getSpiceLevel() > c.maxSpice()) return false;
        if (c.maxEtaMinutes() != null && Geo.etaMinutes(d.getPrepMinutes(), km) > c.maxEtaMinutes()) return false;
        String dishText = d.getName().toLowerCase();
        // every query word must appear in the dish name or the cuisine
        return words.stream().allMatch(w -> dishText.contains(w) || cuisine.contains(w));
    }

    private static Comparator<Dish> dishOrder(String sortBy) {
        Comparator<Dish> rating = Comparator.comparingDouble(Dish::getRating).reversed().thenComparing(Dish::getId);
        if ("price".equalsIgnoreCase(sortBy)) return Comparator.comparingInt(Dish::getPrice).thenComparing(rating);
        // Travel time is the same for every dish at this restaurant.
        if ("eta".equalsIgnoreCase(sortBy)) return Comparator.comparingInt(Dish::getPrepMinutes).thenComparing(rating);
        return rating;
    }

    private static Comparator<RestaurantView> comparator(String sortBy) {
        Comparator<RestaurantView> byRating = Comparator.comparingDouble(RestaurantView::rating).reversed();
        if ("eta".equalsIgnoreCase(sortBy)) return Comparator.comparingInt(RestaurantView::etaMinutes).thenComparing(byRating);
        if ("price".equalsIgnoreCase(sortBy)) {
            return Comparator.comparingInt((RestaurantView v) -> v.dishes().get(0).price()).thenComparing(byRating);
        }
        return byRating.thenComparingInt(RestaurantView::etaMinutes);
    }

    // "Chicken Biryanis" -> [chicken, biryani]
    static List<String> queryWords(String query) {
        if (query == null || query.isBlank()) return List.of();
        return Arrays.stream(query.toLowerCase().split("[^a-z0-9]+"))
                .filter(w -> !w.isEmpty() && (w.length() > 1 || Character.isDigit(w.charAt(0))))
                .map(w -> w.length() > 3 && w.endsWith("s") ? w.substring(0, w.length() - 1) : w)
                .toList();
    }

    // accept "r1", "R001", "1" style ids from humans and LLMs
    private static String normaliseId(String id, char prefix, int width) {
        if (id == null) return "";
        String s = id.trim().toUpperCase();
        String digits = s.startsWith(String.valueOf(prefix)) ? s.substring(1) : s;
        if (digits.length() > width || !digits.matches("[0-9]+")) return s;
        return prefix + "0".repeat(width - digits.length()) + digits;
    }
}
