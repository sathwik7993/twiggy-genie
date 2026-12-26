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
    void aFailedTurnCannotLeaveAnUnseenPreviewReadyToConfirm() {
        gate.startTurn("one dosa");
        preview("cnf_1", 343);
        // Provider failed before endTurn.
        gate.startTurn("yes");
        assertThat(place("cnf_1").allowed()).isFalse();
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

        assertThat(place("cnf_1").errorCode()).isEqualTo("USER_CONFIRMATION_REQUIRED");
    }

    @Test
    void aLaterYesCannotReviveADeclinedPreview() {
        previewTurn("cnf_1", 343);
        answer("no, I want to change something");
        gate.startTurn("yes");
        assertThat(place("cnf_1").allowed()).isFalse();
    }

    @Test
    void destructiveToolsRequireAnExplicitRequestForTheRightTarget() {
        var order = Map.<String, Object>of("order_id", "TWG12345678");
        var dish = Map.<String, Object>of("dish_id", "D0001", "replace_cart", true);
        gate.startTurn("track my order TWG12345678");
        assertThat(gate.check("cancel_order", order).allowed()).isFalse();
        assertThat(gate.check("clear_cart", Map.of()).allowed()).isFalse();
        assertThat(gate.check("add_to_cart", dish).allowed()).isFalse();
        gate.startTurn("cancel TWG12345679");
        assertThat(gate.check("cancel_order", order).allowed()).isFalse();
        gate.startTurn("Cancel order TWG12345678");
        assertThat(gate.check("cancel_order", order).allowed()).isTrue();
        gate.startTurn("please clear my cart");
        assertThat(gate.check("clear_cart", Map.of()).allowed()).isTrue();
        gate.startTurn("replace cart with D0001");
        assertThat(gate.check("add_to_cart", dish).allowed()).isTrue();
        assertThat(gate.check("add_to_cart", Map.of("replace_cart", "true", "dish_id", "D0002")).allowed()).isFalse();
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
            "theek hai", "kar do", "yes, I confirm the amount", "हाँ", "हां, कर दो", "Yes, please place it!"})
    void countsAsYes(String message) {
        assertThat(ConfirmationGate.isYes(message)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"no", "don't place it", "don’t", "not now, ok?", "ok wait", "yes but change the dosa",
            "cancel kar do", "nahi", "mat karo", "is it ok to add a coke?", "what is the eta", "hmm", "that was okayish",
            "sure, tell me more", "yes, make it two", "yes if it arrives by 8", "I didn't confirm", "can you confirm"})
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
