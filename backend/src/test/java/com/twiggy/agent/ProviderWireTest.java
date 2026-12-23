package com.twiggy.agent;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import com.twiggy.TestcontainersConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

// The real Spring AI model against a tiny fake OpenAI-compatible server, to check what
// actually goes over the wire to a provider.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"LLM_API_KEY=test-key", "LLM_MODEL=some-model"})
@Import(TestcontainersConfiguration.class)
class ProviderWireTest extends AgentTestSupport {

    private static final List<String> requests = new CopyOnWriteArrayList<>();
    private static final HttpServer provider = startProvider();

    @DynamicPropertySource
    static void baseUrl(DynamicPropertyRegistry registry) {
        registry.add("LLM_BASE_URL", () -> "http://localhost:" + provider.getAddress().getPort() + "/v1beta/openai");
    }

    @AfterAll
    static void stop() {
        provider.stop(0);
    }

    @Test
    void toolsAndToolResultsAreSentInOpenAiFormat() {
        var response = post(token(), "/api/chat/sync", "{\"message\":\"what is in my cart\"}");

        assertThat((String) JsonPath.read(response.body(), "$.reply")).isEqualTo("Your cart is empty.");
        assertThat((Integer) JsonPath.read(response.body(), "$.usage.input_tokens")).isEqualTo(22);
        assertThat(requests).hasSize(2);
        assertThat((String) JsonPath.read(requests.get(0), "$.model")).isEqualTo("some-model");
        assertThat((List<?>) JsonPath.read(requests.get(0), "$.tools")).hasSize(11);
        assertThat((List<String>) JsonPath.read(requests.get(1), "$.messages[*].role"))
                .containsExactly("system", "user", "assistant", "tool");
    }

    private static HttpServer startProvider() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/v1beta/openai/chat/completions", exchange -> {
                requests.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] body = completion(requests.size() == 1 ? """
                        {"role":"assistant","content":null,"tool_calls":[{"id":"c1","type":"function",
                         "function":{"name":"view_cart","arguments":"{}"}}]}"""
                        : """
                        {"role":"assistant","content":"Your cart is empty."}""");
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] completion(String message) {
        return """
                {"id":"x","object":"chat.completion","created":1,"model":"some-model",
                 "choices":[{"index":0,"finish_reason":"stop","message":%s}],
                 "usage":{"prompt_tokens":11,"completion_tokens":5,"total_tokens":16}}"""
                .formatted(message).getBytes(StandardCharsets.UTF_8);
    }
}
