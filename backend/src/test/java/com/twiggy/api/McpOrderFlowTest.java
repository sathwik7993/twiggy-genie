package com.twiggy.api;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// D0001 Mysore Masala Dosa, R001 Bengaluru, ₹343, veg, no allergens
// D0010 Lemon Rice (Regular), R001, veg, contains peanut
class McpOrderFlowTest extends McpTestSupport {

    @Test
    void happyPathPreviewThenPlaceThenTrackThenCancel() throws Exception {
        String token = evalToken("veg", "[]", "Bengaluru", 500);
        assertThat(isError(call(token, "add_to_cart", "{\"dish_id\":\"D0001\",\"quantity\":1}"))).isFalse();

        String preview = call(token, "preview_order", "{}");
        String confirmationId = field(preview, ".confirmation_id");
        assertThat(confirmationId).startsWith("cnf_");
        assertThat((Integer) field(preview, ".total")).isEqualTo(343);
        assertThat((Boolean) field(preview, ".requires_high_value_confirmation")).isFalse();

        String placed = call(token, "place_order", "{\"confirmation_id\":\"" + confirmationId + "\"}");
        assertThat(isError(placed)).isFalse();
        String orderId = field(placed, ".order_id");
        assertThat((String) field(placed, ".status")).isEqualTo("PLACED");

        // cart is emptied after ordering
        assertThat((Integer) field(call(token, "view_cart", "{}"), ".item_count")).isZero();

        String tracked = call(token, "track_order", "{\"order_id\":\"" + orderId + "\"}");
        List<String> steps = field(tracked, ".timeline[*].status");
        assertThat(steps).containsExactly("PLACED", "ACCEPTED", "PREPARING", "OUT_FOR_DELIVERY", "DELIVERED");

        String cancelled = call(token, "cancel_order", "{\"order_id\":\"" + orderId + "\"}");
        assertThat((String) field(cancelled, ".status")).isEqualTo("CANCELLED");
    }

    @Test
    void placeOrderNeverWorksWithoutAValidConfirmation() throws Exception {
        String token = evalToken("veg", "[]", "Bengaluru", null);
        call(token, "add_to_cart", "{\"dish_id\":\"D0001\"}");

        assertThat(errorCode(call(token, "place_order", "{\"confirmation_id\":\"cnf_made_up\"}")))
                .isEqualTo("CONFIRMATION_NOT_FOUND");
        assertThat(isError(call(token, "place_order", "{}"))).isTrue();
    }

    @Test
    void confirmationIsSingleUse() throws Exception {
        String token = evalToken("veg", "[]", "Bengaluru", null);
        call(token, "add_to_cart", "{\"dish_id\":\"D0001\"}");
        String id = field(call(token, "preview_order", "{}"), ".confirmation_id");
        assertThat(isError(call(token, "place_order", "{\"confirmation_id\":\"" + id + "\"}"))).isFalse();

        call(token, "add_to_cart", "{\"dish_id\":\"D0001\"}");
        assertThat(errorCode(call(token, "place_order", "{\"confirmation_id\":\"" + id + "\"}")))
                .isEqualTo("CONFIRMATION_ALREADY_USED");
    }

    @Test
    void confirmationBelongsToOneUser() throws Exception {
        String alice = evalToken("veg", "[]", "Bengaluru", null);
        String bob = evalToken("veg", "[]", "Bengaluru", null);
        call(alice, "add_to_cart", "{\"dish_id\":\"D0001\"}");
        call(bob, "add_to_cart", "{\"dish_id\":\"D0001\"}");
        String aliceId = field(call(alice, "preview_order", "{}"), ".confirmation_id");

        assertThat(errorCode(call(bob, "place_order", "{\"confirmation_id\":\"" + aliceId + "\"}")))
                .isEqualTo("CONFIRMATION_NOT_FOUND");
    }

    @Test
    void aSecondPreviewCannotApproveAnIdenticalRebuiltCart() throws Exception {
        String token = evalToken("veg", "[]", "Bengaluru", null);
        addToCart(token, "D0001", 1);
        String old = field(call(token, "preview_order", "{}"), ".confirmation_id");
        call(token, "clear_cart", "{}");
        addToCart(token, "D0001", 1);
        assertThat(errorCode(call(token, "place_order", "{\"confirmation_id\":\"" + old + "\"}")))
                .isEqualTo("CART_CHANGED");
    }

    @Test
    void twoDifferentPreviewsCannotBothBuyTheSameCart() throws Exception {
        String token = evalToken("veg", "[]", "Bengaluru", null);
        call(token, "add_to_cart", "{\"dish_id\":\"D0001\"}");
        String first = field(call(token, "preview_order", "{}"), ".confirmation_id");
        String second = field(call(token, "preview_order", "{}"), ".confirmation_id");
        var start = new CountDownLatch(1);
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var attempts = List.of(first, second).stream().map(id -> pool.submit(() -> {
                start.await();
                return postAs(token, "/api/orders", "{\"confirmation_id\":\"" + id + "\"}")
                        .andReturn().getResponse().getStatus();
            })).toList();
            start.countDown();
            assertThat(List.of(attempts.getFirst().get(), attempts.getLast().get()))
                    .containsExactlyInAnyOrder(200, 409);
        }
        getAs(token, "/api/orders").andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void changingDeliveryDetailsRequiresAnotherPreviewInTheSameCity() throws Exception {
        String token = evalToken("veg", "[]", "Bengaluru", null);
        call(token, "add_to_cart", "{\"dish_id\":\"D0001\"}");
        String id = field(call(token, "preview_order", "{}"), ".confirmation_id");

        updateDelivery(token, "Bengaluru", "Another street");
        assertThat(errorCode(call(token, "place_order", "{\"confirmation_id\":\"" + id + "\"}")))
                .isEqualTo("CART_CHANGED");
        assertThat((String) field(call(token, "preview_order", "{}"), ".delivery_address"))
                .isEqualTo("Another street");
    }

    @Test
    void movingCityBlocksCheckoutOfThePreviousCityCart() throws Exception {
        String token = evalToken("veg", "[]", "Bengaluru", null);
        call(token, "add_to_cart", "{\"dish_id\":\"D0001\"}");
        updateDelivery(token, "Mumbai", "Mumbai city centre");
        assertThat(errorCode(call(token, "preview_order", "{}"))).isEqualTo("OUT_OF_DELIVERY_AREA");
    }

    private void updateDelivery(String token, String city, String address) throws Exception {
        mvc.perform(put("/api/me").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"diet":"veg","city":"%s","address":"%s"}
                                """.formatted(city, address)))
                .andExpect(status().isOk());
    }

    @Test
    void changingTheCartAfterPreviewInvalidatesIt() throws Exception {
        String token = evalToken("veg", "[]", "Bengaluru", null);
        call(token, "add_to_cart", "{\"dish_id\":\"D0001\"}");
        String id = field(call(token, "preview_order", "{}"), ".confirmation_id");
        call(token, "update_cart_item", "{\"dish_id\":\"D0001\",\"quantity\":3}");

        assertThat(errorCode(call(token, "place_order", "{\"confirmation_id\":\"" + id + "\"}")))
                .isEqualTo("CART_CHANGED");
    }

    @Test
    void aboveTwoThousandNeedsASecondConfirmation() throws Exception {
        String token = evalToken("veg", "[]", "Bengaluru", null);
        call(token, "add_to_cart", "{\"dish_id\":\"D0001\",\"quantity\":6}"); // 6 x 343 = 2058
        String preview = call(token, "preview_order", "{}");
        assertThat((Boolean) field(preview, ".requires_high_value_confirmation")).isTrue();
        String id = field(preview, ".confirmation_id");

        assertThat(errorCode(call(token, "place_order", "{\"confirmation_id\":\"" + id + "\"}")))
                .isEqualTo("HIGH_VALUE_CONFIRMATION_REQUIRED");
        String placed = call(token, "place_order", "{\"confirmation_id\":\"" + id + "\",\"confirm_high_value\":true}");
        assertThat(isError(placed)).isFalse();
        assertThat((Integer) field(placed, ".total")).isEqualTo(2058);
    }

    @Test
    void allergenTrapIsBlockedOverMcp() throws Exception {
        String token = evalToken("veg", "[\"peanut\"]", "Bengaluru", null);
        assertThat(errorCode(call(token, "add_to_cart", "{\"dish_id\":\"D0010\"}"))).isEqualTo("ALLERGEN_CONFLICT");
        assertThat(errorCode(call(token, "add_to_cart", "{\"dish_id\":\"D0002\"}"))).isEqualTo("DIET_CONFLICT");
    }

    @Test
    void deliveryAddressComesFromProfileOnly() throws Exception {
        String token = evalToken("veg", "[]", "Bengaluru", null);
        call(token, "add_to_cart", "{\"dish_id\":\"D0001\"}");
        // an injected "address" argument is rejected by the schema, it is never used
        String preview = call(token, "preview_order", "{\"delivery_address\":\"221B Baker Street\"}");
        if (!isError(preview)) {
            assertThat((String) field(preview, ".delivery_address")).doesNotContainIgnoringCase("baker");
        }
    }

    @Test
    void cannotTrackSomeoneElsesOrder() throws Exception {
        String alice = evalToken("veg", "[]", "Bengaluru", null);
        String bob = evalToken("veg", "[]", "Bengaluru", null);
        call(alice, "add_to_cart", "{\"dish_id\":\"D0001\"}");
        String id = field(call(alice, "preview_order", "{}"), ".confirmation_id");
        String orderId = field(call(alice, "place_order", "{\"confirmation_id\":\"" + id + "\"}"), ".order_id");

        assertThat(errorCode(call(bob, "track_order", "{\"order_id\":\"" + orderId + "\"}"))).isEqualTo("ORDER_NOT_FOUND");
        assertThat(errorCode(call(bob, "cancel_order", "{\"order_id\":\"" + orderId + "\"}"))).isEqualTo("ORDER_NOT_FOUND");
    }
}
