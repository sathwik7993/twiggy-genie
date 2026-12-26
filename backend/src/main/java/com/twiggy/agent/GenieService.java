package com.twiggy.agent;

import com.twiggy.common.ApiException;
import com.twiggy.user.User;
import com.twiggy.user.UserService;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

// One chat request from start to finish: memory, gate, MCP connection, loop, stats.
@Service
class GenieService {

    static final int MAX_MESSAGE_LENGTH = 2000;

    private final UserService users;
    private final ConversationStore conversations;
    private final SystemPrompt prompt;
    private final AgentLoop loop;
    private final GenieProperties properties;
    private final ObjectMapper json;
    private final Environment environment;

    GenieService(UserService users, ConversationStore conversations, SystemPrompt prompt, AgentLoop loop,
                 GenieProperties properties, ObjectMapper json, Environment environment) {
        this.users = users;
        this.conversations = conversations;
        this.prompt = prompt;
        this.loop = loop;
        this.properties = properties;
        this.json = json;
        this.environment = environment;
    }

    boolean configured() {
        return properties.llmConfigured();
    }

    // checked before any stream is opened, so these come back as ordinary HTTP errors
    void check(ChatRequest request) {
        if (request.message() == null || request.message().isBlank()) {
            throw ApiException.badRequest("EMPTY_MESSAGE", "Type a message first");
        }
        if (request.message().length() > MAX_MESSAGE_LENGTH) {
            throw ApiException.badRequest("MESSAGE_TOO_LONG",
                    "Keep the message under " + MAX_MESSAGE_LENGTH + " characters");
        }
        if (!configured()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "LLM_NOT_CONFIGURED",
                    "Genie has no language model yet: set LLM_API_KEY and LLM_MODEL");
        }
    }

    ChatReply chat(long userId, String token, ChatRequest request, EventSink sink) {
        long started = System.nanoTime();
        var conversation = conversations.open(userId, request.conversationId());
        if (!conversation.lock.tryLock()) {
            throw ApiException.conflict("CONVERSATION_BUSY", "Genie is still answering your last message", null);
        }
        try {
            sink.send(AgentEvent.conversation(conversation.id));
            User user = users.get(userId);
            List<Message> turn = new ArrayList<>();
            turn.add(new UserMessage(request.message()));
            conversation.gate.startTurn(request.message());

            AgentLoop.Outcome outcome;
            try (var mcp = McpToolClient.connect(mcpUrl(), token, json)) {
                outcome = loop.run(prompt.render(user), conversation.history(), turn, mcp, conversation.gate, sink);
                if (!sink.closed()) conversation.gate.endTurn(); // a reply nobody saw does not count
            } finally {
                conversation.addTurn(turn); // keep what was done even if the model failed halfway
            }

            long latency = (System.nanoTime() - started) / 1_000_000;
            double cost = properties.costUsd(outcome.usage());
            sink.send(AgentEvent.done(
                    new AgentEvent.Done(latency, outcome.toolCalls().size(), outcome.usage(), cost)));
            return new ChatReply(conversation.id, outcome.reply(), outcome.toolCalls(), outcome.usage(), cost, latency);
        } finally {
            conversation.lock.unlock();
        }
    }

    // by default our own server; local.server.port is the real port, also when tests pick a random one
    private String mcpUrl() {
        if (properties.mcpUrl() != null && !properties.mcpUrl().isBlank()) return properties.mcpUrl();
        String port = environment.getProperty("local.server.port", environment.getProperty("server.port", "8080"));
        return "http://localhost:" + port + "/mcp";
    }
}
