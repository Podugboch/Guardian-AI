"""Validate synthetic supervised examples and keep evaluation splits distinct."""
import json
from pathlib import Path
from intelligence.conversation import TOPICS

ROOT = Path(__file__).parent
SPLITS = ("train_topics.jsonl", "eval_topics.jsonl", "eval_validation.jsonl", "eval_training_holdout.jsonl", "train_topics_v2_extra.jsonl", "eval_v2_holdout.jsonl")

def load_split(name):
    rows = [json.loads(line) for line in (ROOT / name).read_text(encoding="utf-8").splitlines() if line.strip()]
    if not rows:
        raise ValueError("Empty split")
    for row in rows:
        if set(row) != {"id", "message", "previous", "expected"} or not isinstance(row["message"], str) or not row["message"].strip():
            raise ValueError("Invalid example")
        for key in ("previous", "expected"):
            topics = row[key]
            if not isinstance(topics, list) or any(t not in TOPICS for t in topics) or len(set(topics)) != len(topics):
                raise ValueError("Invalid topic list")
        if not row["expected"] or ("summary" in row["expected"] and len(row["expected"]) > 1):
            raise ValueError("Invalid target")
    return rows

def validate_splits():
    seen_ids = set()
    seen_inputs = set()
    counts = {}
    for name in SPLITS:
        rows = load_split(name)
        counts[name] = len(rows)
        for row in rows:
            key = (" ".join(row["message"].lower().split()), tuple(sorted(row["previous"])))
            if row["id"] in seen_ids or key in seen_inputs:
                raise ValueError("Duplicate across dataset splits")
            seen_ids.add(row["id"])
            seen_inputs.add(key)
    return counts

if __name__ == "__main__":
    print(json.dumps(validate_splits(), indent=2))
