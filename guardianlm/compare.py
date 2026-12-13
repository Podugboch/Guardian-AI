"""Summarize benchmark artifacts without inventing missing results."""
import argparse
import json
from pathlib import Path

CANDIDATES = {"rules": "rules", "gemma3-270m": "gemma3:270m", "qwen3-06b": "qwen3:0.6b"}

def summarize(root: Path, filename: str = "result.json") -> str:
    lines = ["# GuardianLM smoke benchmark", "",
             "| Candidate | Cases | Exact match | Errors | Median latency | First request | Over 8s |",
             "|---|---:|---:|---:|---:|---:|---:|"]
    missing = []
    for folder, model in CANDIDATES.items():
        try:
            data = json.loads((root / ("guardianlm-" + folder) / filename).read_text())
            if data["model"] != model or data["cases"] <= 0:
                raise ValueError("invalid report")
            lines.append(f"| {model} | {data['cases']} | {data['exact_match']:.1%} | {data['errors']} | "
                         f"{data['median_seconds']:.3f}s | {data['first_seconds']:.3f}s | {data['over_8s']} |")
        except (OSError, ValueError, TypeError, KeyError):
            missing.append(model)
            lines.append(f"| {model} | — | — | — | — | — | — |")
    lines.extend(["", "Missing/invalid reports: " + (", ".join(missing) if missing else "none") + ".",
                  "", "Synthetic topic-routing smoke test only. Not a training run, Android benchmark, or general reasoning evaluation.",
                  "The 8-second column reflects the existing backend model timeout; elapsed wall-clock time is not a guaranteed timeout measurement.",
                  "First request includes model loading when cold. CPU runner results do not predict phone performance.",
                  "No foundation model selected automatically. Review errors, accuracy, licence and resource use before selection."])
    return "\n".join(lines)

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    parser.add_argument("--validation", action="store_true")
    args = parser.parse_args()
    print(summarize(args.directory, "validation.json" if args.validation else "result.json"))

if __name__ == "__main__":
    main()
