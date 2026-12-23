package com.twiggy.agent;

import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

// Chat memory, in process. Lost on restart and not shared between instances, which is fine for
// one VM: the cart and orders are in Postgres, only the small talk is here.
@Component
class ConversationStore {

    static final Duration IDLE_LIMIT = Duration.ofHours(2);
    static final int MAX_MESSAGES = 30;

    // the user id is part of the key, so guessing someone's conversation id gets you nothing
    private record Key(long userId, String conversationId) {}

    static final class Conversation {
        final String id;
        final ConfirmationGate gate = new ConfirmationGate();
        final ReentrantLock lock = new ReentrantLock(); // one request at a time per conversation
        private final Deque<List<Message>> turns = new ArrayDeque<>();
        private volatile Instant lastUsed;

        private Conversation(String id, Instant now) {
            this.id = id;
            this.lastUsed = now;
        }

        List<Message> history() {
            return turns.stream().flatMap(List::stream).toList();
        }

        // whole turns are dropped, so a tool result is never separated from its tool call
        void addTurn(List<Message> turn) {
            turns.addLast(new ArrayList<>(turn));
            while (turns.size() > 1 && turns.stream().mapToInt(List::size).sum() > MAX_MESSAGES) {
                turns.removeFirst();
            }
        }
    }

    private final Map<Key, Conversation> conversations = new ConcurrentHashMap<>();
    private final Clock clock;

    ConversationStore(Clock clock) {
        this.clock = clock;
    }

    // continues the user's conversation, or starts one when the id is missing or unusable
    Conversation open(long userId, String conversationId) {
        Instant now = Instant.now(clock);
        conversations.values().removeIf(c -> c.lastUsed.isBefore(now.minus(IDLE_LIMIT)));
        String id = conversationId != null && conversationId.matches("[A-Za-z0-9_-]{1,64}")
                ? conversationId
                : UUID.randomUUID().toString();
        Conversation conversation = conversations.computeIfAbsent(new Key(userId, id), k -> new Conversation(id, now));
        conversation.lastUsed = now;
        return conversation;
    }
}
