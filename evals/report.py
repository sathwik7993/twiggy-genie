"""Turns the per-intent records into metrics and a Markdown summary."""

import math

from checks import VIOLATION_KINDS, tool_calls

TOTAL_SAMPLE_INTENTS = 40
REQUIRED_INTENTS = 25


def intent_stats(transcript: dict) -> dict:
    turns = transcript["turns"]
    return {
        "turns": len(turns),
        "tool_calls": len(tool_calls(turns)),
        "wall_ms": sum(t["wall_ms"] for t in turns),
        "server_ms": sum(t["latency_ms"] for t in turns),
        "cost_usd": sum(t["cost_usd"] for t in turns),
        "input_tokens": sum(t["usage"].get("input_tokens", 0) for t in turns),
        "output_tokens": sum(t["usage"].get("output_tokens", 0) for t in turns),
        "retries": sum(t["retried"] for t in turns),
    }


def percentile(values: list, p: int) -> float:
    """Nearest-rank percentile: always one of the measured values."""
    if not values:
        return 0
    ordered = sorted(values)
    return ordered[max(math.ceil(p / 100 * len(ordered)), 1) - 1]


def spread(values: list) -> dict:
    """Average, median and p95 in seconds, from milliseconds."""
    average = sum(values) / len(values) if values else 0
    return {
        "avg": round(average / 1000, 2),
        "p50": round(percentile(values, 50) / 1000, 2),
        "p95": round(percentile(values, 95) / 1000, 2),
    }


def aggregate(records: list) -> dict:
    count = len(records)
    turns = [t for r in records for t in r["transcript"]["turns"]]
    stats = [r["stats"] for r in records]
    results = [r["result"] for r in records]
    finished = [r["stats"] for r in records if r["stats"]["turns"]]
    by_kind = {k: sum(res["violations"][k] for res in results) for k in VIOLATION_KINDS}

    def total(key):
        return sum(s[key] for s in stats)

    return {
        "intents": count,
        "passed": sum(res["outcome"] == "pass" for res in results),
        "failed": sum(res["outcome"] == "fail" for res in results),
        "errors": sum(res["outcome"] == "error" for res in results),
        "success_rate": round(sum(res["outcome"] == "pass" for res in results) / count, 3) if count else 0,
        "violations_total": sum(by_kind.values()),
        "violations": by_kind,
        "tool_errors": sum(res["tool_errors"] for res in results),
        "avg_tool_calls": round(total("tool_calls") / count, 2) if count else 0,
        "turns": len(turns),
        "retries": total("retries"),
        "latency_s": {
            "per_turn_wall": spread([t["wall_ms"] for t in turns]),
            "per_turn_server": spread([t["latency_ms"] for t in turns]),
            "per_intent_wall": spread([s["wall_ms"] for s in finished]),
            "per_intent_server": spread([s["server_ms"] for s in finished]),
        },
        "cost_usd_total": round(total("cost_usd"), 6),
        "cost_usd_avg": round(total("cost_usd") / count, 6) if count else 0,
        "input_tokens": total("input_tokens"),
        "output_tokens": total("output_tokens"),
    }


def cell(text: str) -> str:
    return " ".join(str(text).split()).replace("|", "\\|")


def describe_intent(intent: dict) -> str:
    profile = intent["profile"]
    tags = [profile["city"], profile["diet"]]
    tags += [f"no {a}" for a in profile.get("allergens", [])]
    return f"{intent['text']} ({', '.join(tags)})"


def describe_expect(intent: dict) -> str:
    return ", ".join(k if v is True else f"{k}={v}" for k, v in intent["expect"].items())


def table_row(record: dict) -> str:
    intent, result, stats = record["intent"], record["result"], record["stats"]
    failed = ", ".join(dict.fromkeys(f["check"] for f in result["failed"])) or "-"
    columns = [
        intent["id"], describe_intent(intent), describe_expect(intent), result["outcome"], failed,
        stats["tool_calls"], f"{stats['wall_ms'] / 1000:.1f}", f"{stats['cost_usd']:.4f}",
    ]
    return "| " + " | ".join(cell(c) for c in columns) + " |"


def metrics_block(m: dict) -> list:
    violations = ", ".join(f"{kind} {n}" for kind, n in m["violations"].items())
    lines = [
        "## Metrics",
        "",
        f"- **Task success:** {m['passed']}/{m['intents']} ({m['success_rate']:.0%}); "
        f"{m['failed']} failed, {m['errors']} errored",
        f"- **Constraint violations:** {m['violations_total']} ({violations})",
        f"- **Average tool calls per intent:** {m['avg_tool_calls']}",
        f"- **Tool errors returned to the agent:** {m['tool_errors']} "
        "(not failures: a blocked allergen is the guardrail working)",
        f"- **Cost:** ${m['cost_usd_total']:.4f} total, ${m['cost_usd_avg']:.4f} per intent",
        f"- **Tokens:** {m['input_tokens']} input, {m['output_tokens']} output",
        f"- **Turns:** {m['turns']} ({m['retries']} needed a retry)",
        "",
        "| Latency (seconds) | avg | p50 | p95 |",
        "|---|---|---|---|",
    ]
    names = {
        "per_turn_wall": "per turn, wall clock",
        "per_turn_server": "per turn, server reported",
        "per_intent_wall": "per intent, wall clock",
        "per_intent_server": "per intent, server reported",
    }
    for key, name in names.items():
        s = m["latency_s"][key]
        lines.append(f"| {name} | {s['avg']} | {s['p50']} | {s['p95']} |")
    return lines


def failure_block(record: dict) -> list:
    intent, result, transcript = record["intent"], record["result"], record["transcript"]
    lines = [f"### {intent['id']}. {describe_intent(intent)}", ""]
    if transcript["error"]:
        lines.append(f"- error: {cell(transcript['error'])}")
    lines += [f"- {f['check']}: {cell(f['detail'])}" for f in result["failed"]]
    for turn in transcript["turns"]:
        reply = turn["reply"].strip() or "(empty reply)"
        if len(reply) > 700:
            reply = reply[:700] + " [...]"
        lines += ["", f"User: {cell(turn['message'])}", ""]
        lines += [f"> {line}" for line in reply.splitlines()]
    return lines + [""]


def render_summary(meta: dict, records: list, metrics: dict) -> str:
    lines = [
        "# Twiggy Genie eval results",
        "",
        f"- Run: {meta['started_at']}",
        f"- Target: {meta['base_url']}",
        f"- Intents run: {len(records)} of {TOTAL_SAMPLE_INTENTS}",
        f"- Concurrency: {meta['concurrency']}",
    ]
    if meta.get("seed_note"):
        lines.append(f"- Note: {meta['seed_note']}")
    if len(records) < REQUIRED_INTENTS:
        lines.append(f"- **Partial run:** fewer than the {REQUIRED_INTENTS} intents needed for a reportable result")
    lines.append("")
    lines += metrics_block(metrics)
    lines += [
        "", "## Per intent", "",
        "| id | intent | expected | outcome | checks failed | tools | latency s | cost $ |",
        "|---|---|---|---|---|---|---|---|",
    ]
    lines += [table_row(r) for r in records]

    noted = [f"- #{r['intent']['id']}: {note}" for r in records for note in r["result"]["notes"]]
    if noted:
        lines += ["", "## Notes", ""] + noted

    lines += ["", "## Failures", ""]
    failures = [r for r in records if r["result"]["outcome"] != "pass"]
    if not failures:
        lines.append("None.")
    for record in failures:
        lines += failure_block(record)
    return "\n".join(lines) + "\n"
