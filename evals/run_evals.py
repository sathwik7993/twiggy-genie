"""Run the Twiggy Genie sample intents end to end and write a report.

    python evals/run_evals.py --base-url http://localhost:8080
"""

import argparse
import json
import sys
from concurrent.futures import ThreadPoolExecutor, as_completed
from datetime import datetime
from pathlib import Path

from api import ApiClient, ApiError
from checks import applicable_checks, build_catalog, evaluate
from conversation import run_conversation
from report import aggregate, describe_intent, intent_stats, render_summary

EVALS_DIR = Path(__file__).resolve().parent
DATA_DIR = EVALS_DIR.parent / "data"


def load_json(path: Path):
    return json.loads(path.read_text(encoding="utf-8"))


def parse_args(argv=None):
    parser = argparse.ArgumentParser(description="Twiggy Genie evaluation harness")
    parser.add_argument("--base-url", default="http://localhost:8080")
    parser.add_argument("--ids", help="comma separated intent ids, e.g. 1,2,3")
    parser.add_argument("--limit", type=int, default=25, help="run the first N intents (default 25)")
    parser.add_argument("--all", action="store_true", help="run all intents")
    parser.add_argument("--concurrency", type=int, default=2)
    parser.add_argument("--out", type=Path, default=EVALS_DIR / "results")
    parser.add_argument("--seed-note", default="", help="free text saved with the results, e.g. model and commit")
    parser.add_argument("--dry-run", action="store_true", help="print the plan, no network")
    args = parser.parse_args(argv)
    if args.limit < 1 or args.concurrency < 1:
        parser.error("--limit and --concurrency must be at least 1")
    return args


def select_intents(intents: list, args) -> list:
    if not args.ids:
        return intents if args.all else intents[:args.limit]
    try:
        wanted = [int(part) for part in args.ids.split(",")]
    except ValueError:
        sys.exit(f"--ids must be numbers separated by commas, got: {args.ids}")
    by_id = {i["id"]: i for i in intents}
    unknown = [n for n in wanted if n not in by_id]
    if unknown:
        sys.exit(f"unknown intent ids: {unknown}")
    return [by_id[n] for n in dict.fromkeys(wanted)]


def print_plan(intents: list, catalog: dict) -> None:
    for intent in intents:
        print(f"#{intent['id']:>2}  {describe_intent(intent)}")
        print(f"     checks: {', '.join(applicable_checks(intent, catalog))}")
    print(f"{len(intents)} intents would run. Nothing was sent.")


def run_one(client: ApiClient, intent: dict, catalog: dict) -> dict:
    transcript = run_conversation(client, intent)
    return {
        "intent": intent,
        "result": evaluate(intent, transcript, catalog),
        "stats": intent_stats(transcript),
        "transcript": transcript,
    }


def status_line(record: dict) -> str:
    result, stats = record["result"], record["stats"]
    if result["outcome"] == "pass":
        mark, reason = "✓", "pass"
    else:
        mark = "✗"
        failed = result["failed"]
        reason = record["transcript"]["error"] or f"{failed[0]['check']}: {failed[0]['detail']}"
    reason = " ".join(reason.split())[:80]
    return (f"{mark} #{record['intent']['id']:>2}  {reason}  "
            f"[{stats['tool_calls']} tools, {stats['wall_ms'] / 1000:.1f}s]")


def run_all(client: ApiClient, intents: list, catalog: dict, concurrency: int) -> list:
    records = []
    with ThreadPoolExecutor(max_workers=concurrency) as pool:
        futures = [pool.submit(run_one, client, intent, catalog) for intent in intents]
        for future in as_completed(futures):
            record = future.result()
            print(status_line(record), flush=True)
            records.append(record)
    return sorted(records, key=lambda r: r["intent"]["id"])


def write_outputs(out_dir: Path, stamp: str, meta: dict, records: list) -> Path:
    metrics = aggregate(records)
    summary = render_summary(meta, records, metrics)
    run_dir = out_dir / stamp
    run_dir.mkdir(parents=True, exist_ok=True)
    results = {"meta": meta, "metrics": metrics, "records": records}
    (run_dir / "results.json").write_text(
        json.dumps(results, indent=2, ensure_ascii=False), encoding="utf-8")
    (run_dir / "summary.md").write_text(summary, encoding="utf-8")
    (out_dir / "latest.md").write_text(summary, encoding="utf-8")
    print(f"\n{metrics['passed']}/{metrics['intents']} passed, "
          f"{metrics['violations_total']} violations, ${metrics['cost_usd_total']:.4f}")
    return run_dir


def main(argv=None) -> int:
    # piped output on Windows is not UTF-8 by default
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    args = parse_args(argv)
    intents = select_intents(load_json(DATA_DIR / "intents.json"), args)
    catalog = build_catalog(load_json(DATA_DIR / "dishes.json"), load_json(DATA_DIR / "restaurants.json"))

    if args.dry_run:
        print_plan(intents, catalog)
        return 0

    client = ApiClient(args.base_url)
    try:
        client.health()
    except ApiError as e:
        print(f"Cannot reach the API at {args.base_url}. Is the backend running?\n  {e}", file=sys.stderr)
        return 2

    started = datetime.now()
    meta = {
        "started_at": started.isoformat(timespec="seconds"),
        "base_url": args.base_url,
        "concurrency": args.concurrency,
        "seed_note": args.seed_note,
        "intent_ids": [i["id"] for i in intents],
    }
    records = run_all(client, intents, catalog, args.concurrency)
    run_dir = write_outputs(args.out, started.strftime("%Y%m%d-%H%M%S"), meta, records)
    print(f"Report: {run_dir / 'summary.md'}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
