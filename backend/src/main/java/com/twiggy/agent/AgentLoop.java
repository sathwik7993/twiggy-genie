package com.twiggy.agent;

import com.twiggy.common.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

// One user turn: ask the model, run the tools it wants, give it the results, repeat until it
// answers in words. We drive this ourselves so every tool call passes the ConfirmationGate.
@Component
class AgentLoop {

    static final int MAX_TOOL_ROUNDS = 8;
    static final String GAVE_UP = "Sorry, I could not finish that. Could you say it again in a simpler way?";
    private static final String NO_MATCHES = "I couldn’t find a dish that matches this search and your profile restrictions. "
            + "Would you like me to look for an alternative?";

    private static final Logger log = LoggerFactory.getLogger(AgentLoop.class);
    // Bedrock can put reasoning inline, even on tool calls. Discard an unfinished block through EOF.
    private static final Pattern REASONING = Pattern.compile("(?is)<(reasoning|think)>.*?(?:</\\1>|\\z)");

    record Outcome(String reply, List<ChatReply.ToolTrace> toolCalls, AgentEvent.Usage usage) {}

    private final ChatModel model;
    private final ObjectMapper json;

    AgentLoop(ChatModel model, ObjectMapper json) {
        this.model = model;
        this.json = json;
    }

    // `turn` starts with the user's message; everything said and done is appended to it,
    // so the caller can keep it as history even if a later model call fails.
    Outcome run(String systemPrompt, List<Message> history, List<Message> turn, McpToolClient mcp,
                ConfirmationGate gate, EventSink sink) {
        List<ToolCallback> tools = mcp.tools();
        List<String> replies = new ArrayList<>();
        List<ChatReply.ToolTrace> traces = new ArrayList<>();
        long inputTokens = 0;
        long outputTokens = 0;

        for (int round = 0; !sink.closed(); round++) {
            // after the last tool round the model gets no tools, so it has to answer
            boolean toolsAllowed = round < MAX_TOOL_ROUNDS;
            ChatResponse response = ask(systemPrompt, history, turn, toolsAllowed ? tools : List.of());
            var usage = response.getMetadata().getUsage();
            inputTokens += usage.getPromptTokens() == null ? 0 : usage.getPromptTokens();
            outputTokens += usage.getCompletionTokens() == null ? 0 : usage.getCompletionTokens();

            AssistantMessage answer = response.getResult() == null ? new AssistantMessage("")
                    : response.getResult().getOutput();
            String text = answer.getText() == null ? "" : REASONING.matcher(answer.getText()).replaceAll("").strip();
            boolean wantsTools = toolsAllowed && answer.hasToolCalls();
            if (!wantsTools) {
                text = gate.checkoutReply(onlyEmptySearches(traces) ? NO_MATCHES : text);
                if (gate.hasPendingPreview() && traces.stream().anyMatch(AgentLoop::emptySearch)) {
                    text = "An earlier search returned no matches under your profile restrictions. "
                            + "Review the option below as an alternative before you confirm.\n\n" + text;
                }
            }
            if (text.isEmpty() && !wantsTools) text = GAVE_UP;
            if (!text.isEmpty()) {
                replies.add(text);
                sink.send(AgentEvent.delta(text));
            }
            if (!wantsTools) {
                turn.add(new AssistantMessage(text));
                break;
            }
            List<ToolResponseMessage.ToolResponse> responses = new ArrayList<>();
            for (var call : answer.getToolCalls()) {
                responses.add(runTool(call, mcp, gate, sink, traces));
            }
            // added together: an API rejects history where a tool call has no result
            turn.add(answer.mutate().content(text).build());
            turn.add(ToolResponseMessage.builder().responses(responses).build());
        }
        return new Outcome(String.join("\n", replies), traces, new AgentEvent.Usage(inputTokens, outputTokens));
    }

    private boolean onlyEmptySearches(List<ChatReply.ToolTrace> traces) {
        return !traces.isEmpty() && traces.stream().allMatch(AgentLoop::emptySearch);
    }

    private static boolean emptySearch(ChatReply.ToolTrace call) {
        return call.name().equals("search_restaurants") && !call.isError()
                && call.result().get("count") instanceof Number count && count.intValue() == 0;
    }

    private ToolResponseMessage.ToolResponse runTool(AssistantMessage.ToolCall call, McpToolClient mcp,
                                                     ConfirmationGate gate, EventSink sink,
                                                     List<ChatReply.ToolTrace> traces) {
        long started = System.nanoTime();
        Map<String, Object> parsed = parseArguments(call.arguments());
        Map<String, Object> arguments = parsed == null ? Map.of() : parsed;
        sink.send(AgentEvent.toolCall(call.id(), call.name(), arguments));

        McpToolClient.Result result;
        if (parsed == null) {
            result = mcp.error("INVALID_ARGUMENT", "Arguments must be a JSON object");
        } else if (sink.closed()) {
            result = mcp.error("CLIENT_DISCONNECTED", "Not run, the user left");
        } else {
            var decision = gate.check(call.name(), arguments);
            if (decision.allowed()) {
                result = mcp.call(call.name(), decision.arguments());
                gate.record(call.name(), !result.isError(), result.body());
            } else {
                result = mcp.error(decision.errorCode(), decision.message());
            }
        }

        long millis = (System.nanoTime() - started) / 1_000_000;
        traces.add(new ChatReply.ToolTrace(call.name(), arguments, result.isError(), result.body(), millis));
        sink.send(AgentEvent.toolResult(call.id(), call.name(), result.isError(), result.body(), millis));
        if (!result.isError()) {
            switch (call.name()) {
                case "add_to_cart", "update_cart_item", "clear_cart" -> sink.send(AgentEvent.cart(result.body()));
                case "place_order", "cancel_order" -> sink.send(AgentEvent.order(result.body()));
                default -> { }
            }
        }
        return new ToolResponseMessage.ToolResponse(call.id(), call.name(), result.text());
    }

    private ChatResponse ask(String systemPrompt, List<Message> history, List<Message> turn, List<ToolCallback> tools) {
        List<Message> messages = new ArrayList<>();
        messages.add(new SystemMessage(systemPrompt));
        messages.addAll(history);
        messages.addAll(turn);
        // start from the configured options (model name, temperature) and add the tools
        ChatOptions defaults = model.getOptions();
        var options = defaults instanceof ToolCallingChatOptions configured
                ? configured.mutate()
                : ToolCallingChatOptions.builder();
        try {
            return model.call(new Prompt(messages, options.toolCallbacks(tools).build()));
        } catch (RuntimeException e) {
            log.warn("LLM call failed", e);
            throw new ApiException(HttpStatus.BAD_GATEWAY, "LLM_ERROR",
                    "The assistant is unavailable right now, please try again");
        }
    }

    // null when the model produced something that is not a JSON object
    private Map<String, Object> parseArguments(String raw) {
        if (raw == null || raw.isBlank()) return Map.of();
        try {
            return json.readValue(raw, new TypeReference<>() {});
        } catch (JacksonException e) {
            return null;
        }
    }
}
