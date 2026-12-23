package com.twiggy.agent;

import com.jayway.jsonpath.JsonPath;
import com.twiggy.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.net.http.HttpResponse;
import java.util.Iterator;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class OrderStreamTest extends AgentTestSupport {

    @Test
    @Timeout(30)
    void sendsTheStatusNowAndAgainWhenItChanges() throws Exception {
        String token = token();
        post(token, "/api/cart/items", "{\"dish_id\":\"D0001\",\"quantity\":1}");
        String confirmation = JsonPath.read(post(token, "/api/orders/preview", "").body(), "$.confirmation_id");
        String order = JsonPath.read(post(token, "/api/orders", "{\"confirmation_id\":\"" + confirmation + "\"}").body(),
                "$.order_id");

        var response = http().send(request(token, "/api/orders/" + order + "/stream").build(),
                HttpResponse.BodyHandlers.ofLines());
        Iterator<String> data = response.body().filter(l -> l.startsWith("data:")).iterator();

        assertThat(data.next()).contains("\"status\":\"PLACED\"");
        post(token, "/api/orders/" + order + "/cancel", "{}");
        assertThat(data.next()).contains("\"status\":\"CANCELLED\"");
        assertThat(data.hasNext()).isFalse(); // the server closes a finished order's stream
    }

    @Test
    void someoneElsesOrderIsNotFound() {
        assertThat(get(token(), "/api/orders/TWGNOTMINE/stream").statusCode()).isEqualTo(404);
    }
}
