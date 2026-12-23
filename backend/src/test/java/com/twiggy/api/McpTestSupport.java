package com.twiggy.api;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

// Talks to /mcp the way a real MCP client does: JSON-RPC 2.0 over streamable HTTP.
abstract class McpTestSupport extends ApiTestSupport {

    private final AtomicInteger ids = new AtomicInteger();

    protected String evalToken(String diet, String allergensJson, String city, Integer budget) throws Exception {
        String body = """
                {"diet":"%s","allergens":%s,"city":"%s","budget":%s}""".formatted(diet, allergensJson, city, budget);
        String response = mvc.perform(post("/api/eval/token").contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.token");
    }

    protected ResultActions rpc(String token, String method, String paramsJson) throws Exception {
        String body = """
                {"jsonrpc":"2.0","id":%d,"method":"%s","params":%s}""".formatted(ids.incrementAndGet(), method, paramsJson);
        var request = post("/mcp").contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM)
                .content(body);
        if (token != null) request.header("Authorization", "Bearer " + token);
        return mvc.perform(request);
    }

    // returns the raw JSON-RPC response body of a tools/call
    protected String call(String token, String tool, String argsJson) throws Exception {
        return rpc(token, "tools/call", """
                {"name":"%s","arguments":%s}""".formatted(tool, argsJson))
                .andReturn().getResponse().getContentAsString();
    }

    protected static boolean isError(String response) {
        Boolean error = JsonPath.read(response, "$.result.isError");
        return Boolean.TRUE.equals(error);
    }

    protected static String errorCode(String response) {
        String text = JsonPath.read(response, "$.result.content[0].text");
        return JsonPath.read(text, "$.error.code");
    }

    protected static <T> T field(String response, String path) {
        return JsonPath.read(response, "$.result.structuredContent" + path);
    }
}
