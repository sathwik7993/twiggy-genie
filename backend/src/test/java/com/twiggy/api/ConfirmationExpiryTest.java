package com.twiggy.api;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

// ttl 0 means every confirmation is already expired by the time place_order runs
@TestPropertySource(properties = "twiggy.orders.preview-ttl-minutes=0")
class ConfirmationExpiryTest extends McpTestSupport {

    @Test
    void expiredConfirmationIsRefused() throws Exception {
        String token = evalToken("veg", "[]", "Bengaluru", null);
        call(token, "add_to_cart", "{\"dish_id\":\"D0001\"}");
        String id = field(call(token, "preview_order", "{}"), ".confirmation_id");
        assertThat(errorCode(call(token, "place_order", "{\"confirmation_id\":\"" + id + "\"}")))
                .isEqualTo("CONFIRMATION_EXPIRED");
    }
}
