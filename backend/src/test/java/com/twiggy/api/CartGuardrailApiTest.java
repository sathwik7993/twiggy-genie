package com.twiggy.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// D0001 Mysore Masala Dosa  (R001 Bengaluru, veg, not jain, no allergens, 343)
// D0002 Chettinad Chicken   (R001, nonveg)
// D0003 Rava Upma           (R001, veg, jain, gluten + tree_nut)
class CartGuardrailApiTest extends ApiTestSupport {

    @Test
    void addsSafeDishAndComputesTotals() throws Exception {
        String token = signup("nonveg", "[]", "Bengaluru");
        addToCart(token, "D0001", 2)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.restaurant_id").value("R001"))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.total").value(686));
    }

    @Test
    void blocksDietViolation() throws Exception {
        String token = signup("veg", "[]", "Bengaluru");
        addToCart(token, "D0002", 1)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error.code").value("DIET_CONFLICT"));
    }

    @Test
    void blocksJainUserFromNonJainVegDish() throws Exception {
        String token = signup("jain", "[]", "Bengaluru");
        addToCart(token, "D0001", 1).andExpect(jsonPath("$.error.code").value("DIET_CONFLICT"));
        addToCart(token, "D0003", 1).andExpect(status().isOk());
    }

    @Test
    void blocksAllergenEvenWhenTypedAsAlias() throws Exception {
        String token = signup("veg", "[\"tree nuts\"]", "Bengaluru");
        addToCart(token, "D0003", 1)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error.code").value("ALLERGEN_CONFLICT"));
        getAs(token, "/api/cart").andExpect(jsonPath("$.item_count").value(0));
    }

    @Test
    void closedRestaurantCannotTakeOrders() throws Exception {
        // R013 is closed in the dataset; sign up in its city so only the closed rule can fail
        String closedDish = closedRestaurantDish();
        String city = cityOf("R013");
        String local = signup("nonveg", "[]", city);
        addToCart(local, closedDish, 1)
                .andExpect(jsonPath("$.error.code").value("RESTAURANT_CLOSED"));
    }

    @Test
    void cannotOrderFromAnotherCity() throws Exception {
        String token = signup("nonveg", "[]", "Mumbai");
        addToCart(token, "D0001", 1).andExpect(jsonPath("$.error.code").value("OUT_OF_DELIVERY_AREA"));
    }

    @Test
    void cartsAreIsolatedPerUser() throws Exception {
        String alice = signup("nonveg", "[]", "Bengaluru");
        String bob = signup("nonveg", "[]", "Bengaluru");
        addToCart(alice, "D0001", 1).andExpect(status().isOk());
        getAs(bob, "/api/cart").andExpect(jsonPath("$.item_count").value(0));
        getAs(alice, "/api/cart").andExpect(jsonPath("$.item_count").value(1));
    }

    @Test
    void oneRestaurantPerCartUnlessReplaced() throws Exception {
        String token = signup("nonveg", "[]", "Bengaluru");
        addToCart(token, "D0001", 1).andExpect(status().isOk());
        String otherDish = firstDishOfAnotherBengaluruRestaurant(token);
        addToCart(token, otherDish, 1)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CART_RESTAURANT_CONFLICT"));
        postAs(token, "/api/cart/items", "{\"dish_id\":\"%s\",\"replace_cart\":true}".formatted(otherDish))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.item_count").value(1));
    }

    @Test
    void quantityLimits() throws Exception {
        String token = signup("nonveg", "[]", "Bengaluru");
        addToCart(token, "D0001", 0).andExpect(jsonPath("$.error.code").value("INVALID_QUANTITY"));
        addToCart(token, "D0001", 26).andExpect(jsonPath("$.error.code").value("INVALID_QUANTITY"));
    }

    private String cityOf(String restaurantId) throws Exception {
        String any = signup("nonveg", "[]", "Bengaluru");
        // menu works for any restaurant, the city is in the response
        String json = getAs(any, "/api/restaurants/" + restaurantId + "/menu").andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.city");
    }

    private String closedRestaurantDish() throws Exception {
        String any = signup("nonveg", "[]", "Bengaluru");
        String json = getAs(any, "/api/restaurants/R013/menu").andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.dishes[0].id");
    }

    private String firstDishOfAnotherBengaluruRestaurant(String token) throws Exception {
        String json = getAs(token, "/api/restaurants?limit=20").andReturn().getResponse().getContentAsString();
        List<String> ids = JsonPath.read(json, "$[?(@.id != 'R001')].dishes[0].id");
        return ids.get(0);
    }
}
