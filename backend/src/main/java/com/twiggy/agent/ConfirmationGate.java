package com.twiggy.agent;

import com.twiggy.order.OrderService;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

// Decides whether Genie may place an order. The model can only ask; the answer comes from what
// the user actually typed and from tool results, so a confused or injected model cannot get past it.
// One instance per conversation, used by one request at a time.
final class ConfirmationGate {

    record Decision(String errorCode, String message, Map<String, Object> arguments) {
        boolean allowed() {
            return errorCode == null;
        }
    }

    private record Preview(String confirmationId, int total, boolean highValue, int turn) {}

    private static final Pattern YES = Pattern.compile(
            "\\b(yes|yeah|yep|confirm|place it|go ahead|ok|okay|sure|haan|ha|theek hai|kar do)\\b");
    private static final Pattern REFUSAL = Pattern.compile(
            "\\b(no|not|don'?t|wait|cancel|stop|nahi|nahin|mat|ruko)\\b");
    // "ok but add a coke" or "ok?" is not a confirmation either
    private static final Pattern STILL_DECIDING = Pattern.compile("\\b(change|add|remove|instead)\\b|\\?");

    private Preview preview;
    private int turn;
    private boolean yesNow;
    private int earlierYeses; // yes replies since the latest preview, not counting this turn

    void startTurn(String userMessage) {
        turn++;
        yesNow = isYes(userMessage);
        if (REFUSAL.matcher(normalise(userMessage)).find()) earlierYeses = 0;
    }

    // Called only when Genie managed to answer. A yes that ended in an error is not counted, so
    // repeating it cannot pass for the second confirmation of a large order.
    void endTurn() {
        if (yesNow && preview != null && preview.turn() < turn) earlierYeses++;
        yesNow = false;
    }

    Decision check(String tool, Map<String, Object> arguments) {
        if (!tool.equals("place_order")) return new Decision(null, null, arguments);

        if (preview == null || preview.turn() == turn) {
            return block("USER_CONFIRMATION_REQUIRED", "The user has not seen an order preview yet. Call preview_order, "
                    + "show the items, total, ETA and address, ask for a clear yes, and stop.");
        }
        if (!yesNow) {
            return block("USER_CONFIRMATION_REQUIRED",
                    "The user's latest message is not a clear yes. Show the preview and ask again.");
        }
        if (!preview.confirmationId().equals(arguments.get("confirmation_id"))) {
            return block("USER_CONFIRMATION_REQUIRED",
                    "That is not the confirmation_id of the latest preview. Use the id from preview_order.");
        }
        if (preview.highValue() && earlierYeses == 0) {
            return block("SECOND_CONFIRMATION_REQUIRED", "The total is ₹" + preview.total() + ", above ₹"
                    + OrderService.HIGH_VALUE_THRESHOLD + ". Ask the user to confirm this amount once more, and stop.");
        }
        // the model never decides this flag, it follows from the user's two yeses
        Map<String, Object> safe = new LinkedHashMap<>(arguments);
        safe.put("confirm_high_value", preview.highValue());
        return new Decision(null, null, safe);
    }

    // feed every tool result back in, so the gate knows which preview is current
    void record(String tool, boolean succeeded, Map<String, Object> result) {
        if (!succeeded) return;
        switch (tool) {
            case "preview_order" -> {
                preview = new Preview((String) result.get("confirmation_id"), ((Number) result.get("total")).intValue(),
                        Boolean.TRUE.equals(result.get("requires_high_value_confirmation")), turn);
                earlierYeses = 0;
            }
            // the user has not seen the new cart (or the order is done), so the old preview is void
            case "add_to_cart", "update_cart_item", "clear_cart", "place_order" -> {
                preview = null;
                earlierYeses = 0;
            }
            default -> { }
        }
    }

    static boolean isYes(String message) {
        String text = normalise(message);
        return YES.matcher(text).find() && !REFUSAL.matcher(text).find() && !STILL_DECIDING.matcher(text).find();
    }

    private static String normalise(String message) {
        return message.toLowerCase().replace('’', '\'');
    }

    private static Decision block(String code, String message) {
        return new Decision(code, message, Map.of());
    }
}
