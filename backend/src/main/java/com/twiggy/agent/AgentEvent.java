package com.twiggy.agent;

import java.util.Map;

// What the browser receives: "event: <name>" plus "data: <json>".
record AgentEvent(String name, Object data) {

    record Usage(long inputTokens, long outputTokens) {}

    record ToolCall(String id, String name, Map<String, Object> arguments) {}

    record ToolResult(String id, String name, boolean isError, Map<String, Object> result, long durationMs) {}

    record Done(long latencyMs, int toolCalls, Usage usage, double costUsd) {}

    static AgentEvent conversation(String conversationId) {
        return new AgentEvent("conversation", Map.of("conversation_id", conversationId));
    }

    static AgentEvent toolCall(String id, String name, Map<String, Object> arguments) {
        return new AgentEvent("tool_call", new ToolCall(id, name, arguments));
    }

    static AgentEvent toolResult(String id, String name, boolean isError, Map<String, Object> result, long durationMs) {
        return new AgentEvent("tool_result", new ToolResult(id, name, isError, result, durationMs));
    }

    static AgentEvent delta(String text) {
        return new AgentEvent("delta", Map.of("text", text));
    }

    static AgentEvent cart(Map<String, Object> cart) {
        return new AgentEvent("cart", cart);
    }

    static AgentEvent order(Map<String, Object> order) {
        return new AgentEvent("order", order);
    }

    static AgentEvent done(Done done) {
        return new AgentEvent("done", done);
    }

    static AgentEvent error(String code, String message) {
        return new AgentEvent("error", Map.of("code", code, "message", message));
    }
}
