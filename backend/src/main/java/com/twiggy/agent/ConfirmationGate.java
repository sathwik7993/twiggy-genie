package com.twiggy.agent;

import com.twiggy.order.OrderService;

import java.util.LinkedHashMap;
import java.util.Locale;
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

    private record Preview(String confirmationId, int total, boolean highValue, Map<String, Object> bill) {}

    boolean hasPendingPreview() {
        return pending != null;
    }

    // The final question determines what the next "yes" means. Use the server's bill.
    String checkoutReply(String fallback) {
        if (pending != null) {
            var bill = pending.bill();
            var text = new StringBuilder("Review your order from ").append(bill.get("restaurant_name"));
            if (bill.get("items") instanceof Iterable<?> items) {
                for (Object item : items) {
                    if (item instanceof Map<?, ?> line) {
                        text.append("\n").append(line.get("quantity")).append(" × ").append(line.get("name"));
                    }
                }
            }
            text.append("\nTotal ₹").append(pending.total()).append(" · ").append(bill.get("eta_minutes"))
                    .append(" min\nDeliver to ").append(bill.get("delivery_address"));
            if (Boolean.TRUE.equals(bill.get("over_budget"))) text.append("\nThis exceeds your usual budget.");
            return text.append("\nPlace this order? Reply yes to confirm.").toString();
        }
        if (preview != null && preview.highValue() && yesNow && earlierYeses == 0) {
            return "The total is ₹" + preview.total() + ". Please confirm this amount again by replying yes.";
        }
        return fallback;
    }

    // Match the entire reply. A yes inside a question or a conditional is not consent.
    private static final Pattern YES = Pattern.compile(
            "(?:yes|yeah|yep|ok|okay|sure|haan|ha|हाँ|हां)(?: please)?"
            + "|(?:(?:yes|yeah|yep|ok|okay|sure|haan|ha|हाँ|हां) )?(?:please )?"
            + "(?:sure|(?:i )?confirm(?: the (?:order|amount))?|place (?:it|(?:the )?order)|go ahead"
            + "|theek hai|kar do|ठीक है|कर दो)(?: please)?");

    private Preview preview;
    private Preview pending;
    private boolean yesNow;
    private String request = "";
    private int earlierYeses; // yes replies since the latest preview, not counting this turn

    void startTurn(String userMessage) {
        pending = null; // discard a preview from an interrupted reply
        yesNow = isYes(userMessage);
        request = userMessage.strip().toLowerCase(Locale.ROOT).replaceAll("[.!]+$", "")
                .replaceAll("\\s+", " ").replaceFirst("^please ", "");
        if (!yesNow) {
            earlierYeses = 0;
            preview = null;
        }
    }

    // Called only when Genie managed to answer. A yes that ended in an error is not counted, so
    // repeating it cannot pass for the second confirmation of a large order.
    void endTurn() {
        if (yesNow && preview != null) earlierYeses++;
        if (pending != null) preview = pending;
        yesNow = false;
    }

    Decision check(String tool, Map<String, Object> arguments) {
        if (tool.equals("clear_cart") && !request.matches("(clear|empty) (my |the )?cart")) {
            return block("USER_CONFIRMATION_REQUIRED", "Ask the user to type 'clear my cart' to empty it.");
        }
        if (tool.equals("cancel_order")) {
            String id = String.valueOf(arguments.get("order_id")).toLowerCase(Locale.ROOT);
            if (!request.equals("cancel " + id) && !request.equals("cancel order " + id)) {
                return block("USER_CONFIRMATION_REQUIRED", "Ask the user to type 'cancel order " + id + "'.");
            }
        }
        if (tool.equals("add_to_cart") && Boolean.parseBoolean(String.valueOf(arguments.get("replace_cart")))) {
            String id = String.valueOf(arguments.get("dish_id")).toLowerCase(Locale.ROOT);
            if (!request.equals("replace cart with " + id)) {
                return block("USER_CONFIRMATION_REQUIRED", "Ask the user to type 'replace cart with " + id + "'.");
            }
        }
        if (!tool.equals("place_order")) return new Decision(null, null, arguments);

        if (preview == null) {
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
                preview = null;
                pending = new Preview((String) result.get("confirmation_id"), ((Number) result.get("total")).intValue(),
                        Boolean.TRUE.equals(result.get("requires_high_value_confirmation")), result);
                earlierYeses = 0;
            }
            // the user has not seen the new cart (or the order is done), so the old preview is void
            case "add_to_cart", "update_cart_item", "clear_cart", "place_order" -> {
                preview = null;
                pending = null;
                earlierYeses = 0;
            }
            default -> { }
        }
    }

    static boolean isYes(String message) {
        String text = message.toLowerCase(Locale.ROOT).strip()
                .replaceAll("[.!।]+$", "").replaceAll("[,\\s]+", " ").strip();
        return YES.matcher(text).matches();
    }

    private static Decision block(String code, String message) {
        return new Decision(code, message, Map.of());
    }
}
