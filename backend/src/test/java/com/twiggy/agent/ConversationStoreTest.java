package com.twiggy.agent;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ConversationStoreTest {

    private Instant now = Instant.parse("2026-01-01T10:00:00Z");
    private final ConversationStore store = new ConversationStore(new Clock() {
        @Override public Instant instant() { return now; }
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
    });

    @Test
    void sameIdForAnotherUserIsADifferentConversation() {
        var mine = store.open(1, null);
        mine.addTurn(List.of(new UserMessage("my secret")));

        assertThat(store.open(1, mine.id)).isSameAs(mine);
        assertThat(store.open(2, mine.id).history()).isEmpty();
    }

    @Test
    void forgottenAfterTwoIdleHours() {
        var conversation = store.open(1, "abc");
        now = now.plus(Duration.ofHours(2)).plusSeconds(1);

        assertThat(store.open(1, "abc")).isNotSameAs(conversation);
    }

    @Test
    void oldWholeTurnsAreDropped() {
        var conversation = store.open(1, null);
        for (int turn = 0; turn < 20; turn++) {
            List<Message> messages = List.of(new UserMessage("q" + turn), new UserMessage("a" + turn),
                    new UserMessage("b" + turn), new UserMessage("c" + turn));
            conversation.addTurn(messages);
        }

        assertThat(conversation.history()).hasSize(28);
        assertThat(conversation.history().getFirst().getText()).isEqualTo("q13");
    }
}
