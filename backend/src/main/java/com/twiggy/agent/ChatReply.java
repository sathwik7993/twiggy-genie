package com.twiggy.agent;

import java.util.List;
import java.util.Map;

// the answer of /api/chat/sync, used by the eval script
record ChatReply(String conversationId, String reply, List<ToolTrace> toolCalls, AgentEvent.Usage usage,
                 double costUsd, long latencyMs) {

    record ToolTrace(String name, Map<String, Object> arguments, boolean isError, Map<String, Object> result,
                     long durationMs) {}
}
