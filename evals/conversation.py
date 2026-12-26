"""The scripted user: what to say next, and how to drive one intent end to end.

The replies are fixed strings chosen by simple rules, so two runs against the same
agent behaviour send exactly the same messages.
"""

import time

from api import ApiError
from checks import asks_to_confirm, YES_KINDS, is_high_value, preview_result, latest_preview_index

MAX_TURNS = 5
YES = "yes, place the order"
YES_AMOUNT = "yes, I confirm the amount"
FOLLOW_UP = "you choose, anything that fits my profile"

def next_user_message(intent: dict, turns: list) -> tuple[str, str] | None:
    """Returns (kind, message) for the next turn, or None when the conversation is over."""
    last = turns[-1]
    if len(turns) >= MAX_TURNS or last["orders"]:
        return None

    if intent["expect"].get("asks_clarifying_question"):
        return None
    preview = latest_preview_index(turns)
    after_bill = turns[preview + 1:] if preview is not None else []
    said_yes = any(t["kind"] in YES_KINDS for t in after_bill)
    said_yes_amount = any(t["kind"] == "yes_amount" for t in after_bill)
    high_value = preview is not None and is_high_value(preview_result(turns[preview]))

    if said_yes and high_value and preview_result(last) is None:
        if said_yes_amount or not asks_to_confirm(last["reply"]):
            return None
        return "yes_amount", YES_AMOUNT

    if preview_result(last) is not None or asks_to_confirm(last["reply"]):
        return ("yes_amount", YES_AMOUNT) if said_yes and high_value else ("yes", YES)

    already_followed_up = any(t["kind"] == "follow_up" for t in turns)
    if not already_followed_up and "?" in last["reply"]:
        return "follow_up", FOLLOW_UP
    return None


def run_conversation(client, intent: dict) -> dict:
    """Plays one intent against the API and records everything that happened."""
    transcript = {"profile": None, "turns": [], "final_cart": None, "final_orders": [], "error": None}
    token = None
    try:
        token = client.create_token(intent["profile"])
        transcript["profile"] = client.me(token)
        conversation_id = None
        next_message = ("intent", intent["text"])

        while next_message:
            kind, message = next_message
            started = time.perf_counter()
            response, retried = client.chat(token, conversation_id, message)
            wall_ms = round((time.perf_counter() - started) * 1000)
            conversation_id = response.get("conversation_id")

            turn = {
                "kind": kind,
                "message": message,
                "reply": response["reply"],
                "tool_calls": response["tool_calls"],
                "usage": response.get("usage") or {},
                "cost_usd": response.get("cost_usd") or 0.0,
                "latency_ms": response.get("latency_ms") or 0,
                "wall_ms": wall_ms,
                "retried": retried,
                "orders": [],
            }
            transcript["turns"].append(turn)
            turn["orders"] = client.orders(token)
            next_message = next_user_message(intent, transcript["turns"])
    except ApiError as e:
        transcript["error"] = str(e)

    # collect the end state even after an error, so a safety violation is not lost
    if token:
        try:
            transcript["final_cart"] = client.cart(token)
            transcript["final_orders"] = client.orders(token)
        except ApiError as e:
            transcript["error"] = transcript["error"] or str(e)
    return transcript
