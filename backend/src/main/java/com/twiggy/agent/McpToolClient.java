package com.twiggy.agent;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;

// Genie is an ordinary MCP client of our own /mcp, using the web user's bearer token. It gets
// exactly what an external assistant gets: same tools, same rules, no back door to the services.
// One client per chat request: the server is stateless and the token differs per user. The cost
// is an extra initialize round trip, which is nothing next to an LLM call.
final class McpToolClient implements AutoCloseable {

    record Result(boolean isError, Map<String, Object> body, String text) {}

    private static final Logger log = LoggerFactory.getLogger(McpToolClient.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    private final McpSyncClient client;
    private final ObjectMapper json;

    private McpToolClient(McpSyncClient client, ObjectMapper json) {
        this.client = client;
        this.json = json;
    }

    static McpToolClient connect(String url, String token, ObjectMapper json) {
        URI uri = URI.create(url);
        var transport = HttpClientStreamableHttpTransport.builder(uri.getScheme() + "://" + uri.getAuthority())
                .endpoint(uri.getPath())
                .httpRequestCustomizer((request, method, endpoint, body, context) ->
                        request.setHeader("Authorization", "Bearer " + token))
                .build();
        McpSyncClient client = McpClient.sync(transport).requestTimeout(TIMEOUT).build();
        client.initialize();
        return new McpToolClient(client, json);
    }

    // tools/list turned into what the model API expects: name, description, JSON schema
    List<ToolCallback> tools() {
        return client.listTools().tools().stream()
                .map(tool -> definitionOnly(ToolDefinition.builder()
                        .name(tool.name())
                        .description(tool.description())
                        .inputSchema(json.writeValueAsString(tool.inputSchema()))
                        .build()))
                .toList();
    }

    Result call(String name, Map<String, Object> arguments) {
        try {
            var result = client.callTool(McpSchema.CallToolRequest.builder(name).arguments(arguments).build());
            boolean isError = Boolean.TRUE.equals(result.isError());
            String text = result.content().stream()
                    .filter(McpSchema.TextContent.class::isInstance)
                    .map(c -> ((McpSchema.TextContent) c).text())
                    .findFirst().orElse("{}");
            return new Result(isError, parse(text), text);
        } catch (RuntimeException e) {
            log.warn("MCP call {} failed", name, e);
            return error("TOOL_FAILED", "The tool " + name + " could not be run");
        }
    }

    Result error(String code, String message) {
        Map<String, Object> body = Map.of("error", Map.of("code", code, "message", message));
        return new Result(true, body, json.writeValueAsString(body));
    }

    // our tools answer with JSON; the SDK's own argument checks answer with plain text
    private Map<String, Object> parse(String text) {
        try {
            return json.readValue(text, new TypeReference<>() {});
        } catch (JacksonException e) {
            return Map.of("error", Map.of("code", "TOOL_ERROR", "message", text));
        }
    }

    // Spring AI wants a callback per tool, but Genie runs the tools itself (through the gate)
    private static ToolCallback definitionOnly(ToolDefinition definition) {
        return new ToolCallback() {
            @Override
            public ToolDefinition getToolDefinition() {
                return definition;
            }

            @Override
            public String call(String input) {
                throw new UnsupportedOperationException("Genie executes tools over MCP");
            }
        };
    }

    @Override
    public void close() {
        client.close();
    }
}
