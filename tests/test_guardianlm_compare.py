import json
import tempfile
import unittest
from pathlib import Path
from guardianlm.compare import summarize

class ComparisonTests(unittest.TestCase):
    def test_missing_reports_not_scored(self):
        with tempfile.TemporaryDirectory() as tmp:
            report = summarize(Path(tmp))
            self.assertIn("| rules | — |", report)
            self.assertIn("Missing/invalid reports: rules, gemma3:270m, qwen3:0.6b", report)
    def test_real_report_displayed(self):
        with tempfile.TemporaryDirectory() as tmp:
            folder = Path(tmp) / "guardianlm-rules"
            folder.mkdir()
            (folder / "result.json").write_text(json.dumps({
                "model": "rules", "cases": 16, "exact_match": .75, "errors": 0,
                "median_seconds": .001, "first_seconds": .002, "over_8s": 0}))
            report = summarize(Path(tmp))
            self.assertIn("| rules | 16 | 75.0% | 0 |", report)
            self.assertIn("Missing/invalid reports: gemma3:270m, qwen3:0.6b", report)
