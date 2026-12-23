package com.twiggy.agent;

import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Value;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

// Real HTTP against the started app, so Genie's MCP client really calls /mcp.
abstract class AgentTestSupport {

    private final HttpClient http = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    private int port;

    protected String token() {
        String response = post(null, "/api/eval/token",
                "{\"diet\":\"veg\",\"allergens\":[],\"city\":\"Bengaluru\",\"budget\":500}").body();
        return JsonPath.read(response, "$.token");
    }

    protected HttpResponse<String> get(String token, String path) {
        return send(request(token, path).GET().build());
    }

    protected HttpResponse<String> post(String token, String path, String json) {
        return send(request(token, path).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build());
    }

    protected HttpRequest.Builder request(String token, String path) {
        var builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (token != null) builder.header("Authorization", "Bearer " + token);
        return builder;
    }

    protected HttpClient http() {
        return http;
    }

    private HttpResponse<String> send(HttpRequest request) {
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException | InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    protected static int orderCount(String ordersJson) {
        return ((java.util.List<?>) JsonPath.read(ordersJson, "$")).size();
    }
}
