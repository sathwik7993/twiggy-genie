package com.twiggy.agent;

import com.jayway.jsonpath.JsonPath;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

// Stands in for the LLM: plays back the steps a test queued, one per model call.
class ScriptedChatModel implements ChatModel {

    final Deque<Function<Prompt, AssistantMessage>> script = new ArrayDeque<>();
    final List<Prompt> prompts = new ArrayList<>();

    @Override
    public synchronized ChatResponse call(Prompt prompt) {
        prompts.add(prompt);
        Function<Prompt, AssistantMessage> step = script.poll();
        if (step == null) throw new IllegalStateException("The test did not script this model call");
        return new ChatResponse(List.of(new Generation(step.apply(prompt))),
                ChatResponseMetadata.builder().usage(new DefaultUsage(1000, 100)).build());
    }

    void says(String text) {
        script.add(prompt -> new AssistantMessage(text));
    }

    void calls(String tool, String arguments) {
        script.add(prompt -> toolCall(tool, arguments));
    }

    // like a real model, takes the confirmation id from the preview it saw earlier
    void placesTheOrder() {
        script.add(prompt -> toolCall("place_order",
                "{\"confirmation_id\":\"" + lastConfirmationId(prompt) + "\"}"));
    }

    private static AssistantMessage toolCall(String tool, String arguments) {
        var call = new AssistantMessage.ToolCall("call_" + UUID.randomUUID(), "function", tool, arguments);
        return AssistantMessage.builder().content("").toolCalls(List.of(call)).build();
    }

    private static String lastConfirmationId(Prompt prompt) {
        String id = null;
        for (var message : prompt.getInstructions()) {
            if (message instanceof ToolResponseMessage tools) {
                for (var response : tools.getResponses()) {
                    if (response.name().equals("preview_order")) {
                        id = JsonPath.read(response.responseData(), "$.confirmation_id");
                    }
                }
            }
        }
        return id;
    }
}
