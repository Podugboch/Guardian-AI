"""Small synthetic smoke benchmark; not an independent production-quality evaluation."""
import argparse
import json
import statistics
import time
from pathlib import Path
from intelligence.conversation import local_topics
from intelligence.ollama_planner import MODELS, OllamaPlanner

def run(model: str, cases: list[dict], timeout: float = 30) -> dict:
    planner = None if model == "rules" else OllamaPlanner(model, timeout=timeout)
    rows = []
    for case in cases:
        start = time.monotonic()
        try:
            topics = (local_topics(case["message"], tuple(case["previous"])) if planner is None
                      else planner.topics(case["message"], tuple(case["previous"])))
            error = None
        except Exception as exc:
            topics = []
            error = type(exc).__name__
        elapsed = time.monotonic() - start
        correct = error is None and set(topics) == set(case["expected"])
        rows.append({"id": case["id"], "expected": case["expected"], "actual": topics,
                     "correct": correct, "seconds": round(elapsed, 3), "error": error})
    return {"model": model, "cases": len(rows), "exact_match": sum(r["correct"] for r in rows) / len(rows),
            "errors": sum(r["error"] is not None for r in rows),
            "median_seconds": round(statistics.median(r["seconds"] for r in rows), 3),
            "first_seconds": rows[0]["seconds"],
            "over_8s": sum(r["seconds"] > 8 for r in rows),
            "timeout_seconds": timeout, "results": rows}

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--model", choices=("rules", *MODELS), default="gemma3:270m")
    parser.add_argument("--timeout", type=float, default=30)
    parser.add_argument("--dataset", choices=("seed", "validation"), default="seed")
    args = parser.parse_args()
    if not 0 < args.timeout <= 120:
        parser.error("timeout must be between 0 and 120 seconds")
    path = Path(__file__).with_name("eval_topics.jsonl" if args.dataset == "seed" else "eval_validation.jsonl")
    cases = [json.loads(line) for line in path.read_text().splitlines() if line.strip()]
    report = run(args.model, cases, args.timeout)
    report["dataset"] = args.dataset
    print(json.dumps(report, indent=2))
    return 1 if report["errors"] else 0

if __name__ == "__main__":
    raise SystemExit(main())
