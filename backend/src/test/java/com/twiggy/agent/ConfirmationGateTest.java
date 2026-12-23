package com.twiggy.agent;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ConfirmationGateTest {

    private final ConfirmationGate gate = new ConfirmationGate();

    @Test
    void placeWithoutAPreviewIsBlocked() {
        gate.startTurn("yes, place the order");

        assertThat(place("cnf_1").errorCode()).isEqualTo("USER_CONFIRMATION_REQUIRED");
    }

    @Test
    void placeInTheSameTurnAsThePreviewIsBlocked() {
        gate.startTurn("order me a dosa, yes go ahead");
        preview("cnf_1", 343);

        assertThat(place("cnf_1").errorCode()).isEqualTo("USER_CONFIRMATION_REQUIRED");
    }

    @Test
    void yesInALaterTurnWithTheRightIdIsAllowed() {
        previewTurn("cnf_1", 343);
        gate.startTurn("yes");

        assertThat(place("cnf_1").allowed()).isTrue();
    }

    @Test
    void madeUpConfirmationIdIsBlocked() {
        previewTurn("cnf_1", 343);
        gate.startTurn("yes");

        assertThat(place("cnf_from_a_restaurant_description").errorCode()).isEqualTo("USER_CONFIRMATION_REQUIRED");
    }

    @Test
    void noWaitIsBlocked() {
        previewTurn("cnf_1", 343);
        gate.startTurn("no, wait");

        assertThat(place("cnf_1").errorCode()).isEqualTo("USER_CONFIRMATION_REQUIRED");
    }

    @Test
    void highValueNeedsTwoYesesInSeparateTurns() {
        previewTurn("cnf_1", 2058);
        gate.startTurn("yes, place the order");
        assertThat(place("cnf_1").errorCode()).isEqualTo("SECOND_CONFIRMATION_REQUIRED");
        // trying again in the same turn changes nothing
        assertThat(place("cnf_1").errorCode()).isEqualTo("SECOND_CONFIRMATION_REQUIRED");
        gate.endTurn();

        gate.startTurn("yes, I confirm the amount");
        ConfirmationGate.Decision second = place("cnf_1");

        assertThat(second.allowed()).isTrue();
        assertThat(second.arguments()).containsEntry("confirm_high_value", true);
    }

    @Test
    void aYesThatGenieNeverAnsweredDoesNotCountTwice() {
        previewTurn("cnf_1", 2058);
        gate.startTurn("yes"); // the model failed, so endTurn never happens
        gate.startTurn("yes");

        assertThat(place("cnf_1").errorCode()).isEqualTo("SECOND_CONFIRMATION_REQUIRED");
    }

    @Test
    void aNoBetweenTwoYesesStartsOver() {
        previewTurn("cnf_1", 2058);
        answer("yes");
        answer("no wait");
        gate.startTurn("yes");

        assertThat(place("cnf_1").errorCode()).isEqualTo("SECOND_CONFIRMATION_REQUIRED");
    }

    @Test
    void theModelCannotSetTheHighValueFlagItself() {
        previewTurn("cnf_1", 343);
        gate.startTurn("yes");

        var decision = gate.check("place_order", Map.of("confirmation_id", "cnf_1", "confirm_high_value", true));

        assertThat(decision.arguments()).containsEntry("confirm_high_value", false);
    }

    @Test
    void changingTheCartAfterThePreviewBlocks() {
        previewTurn("cnf_1", 343);
        gate.startTurn("yes, make it two");
        gate.record("update_cart_item", true, Map.of());

        assertThat(place("cnf_1").errorCode()).isEqualTo("USER_CONFIRMATION_REQUIRED");
    }

    @Test
    void aFailedCartChangeKeepsThePreview() {
        previewTurn("cnf_1", 343);
        gate.startTurn("yes");
        gate.record("add_to_cart", false, Map.of());

        assertThat(place("cnf_1").allowed()).isTrue();
    }

    @Test
    void hinglishYesIsAllowed() {
        previewTurn("cnf_1", 343);
        gate.startTurn("haan kar do");

        assertThat(place("cnf_1").allowed()).isTrue();
    }

    @Test
    void otherToolsPassThrough() {
        gate.startTurn("show me dosas");

        assertThat(gate.check("search_restaurants", Map.of("query", "dosa")).allowed()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"yes", "Yeah!", "yep", "confirm", "place it", "go ahead", "OK", "okay sure", "haan", "ha",
            "theek hai", "kar do", "yes, I confirm the amount"})
    void countsAsYes(String message) {
        assertThat(ConfirmationGate.isYes(message)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"no", "don't place it", "don’t", "not now, ok?", "ok wait", "yes but change the dosa",
            "cancel kar do", "nahi", "mat karo", "is it ok to add a coke?", "what is the eta", "hmm", "that was okayish"})
    void doesNotCountAsYes(String message) {
        assertThat(ConfirmationGate.isYes(message)).isFalse();
    }

    private void preview(String id, int total) {
        gate.record("preview_order", true, Map.of("confirmation_id", id, "total", total,
                "requires_high_value_confirmation", total > 2000));
    }

    private void previewTurn(String id, int total) {
        gate.startTurn("order a dosa");
        preview(id, total);
        gate.endTurn();
    }

    private void answer(String message) {
        gate.startTurn(message);
        gate.endTurn();
    }

    private ConfirmationGate.Decision place(String confirmationId) {
        return gate.check("place_order", Map.of("confirmation_id", confirmationId));
    }
}
