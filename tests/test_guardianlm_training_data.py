import unittest
from guardianlm.training_data import validate_splits
from guardianlm.train_qwen import parse

class TrainingDataTests(unittest.TestCase):
    def test_splits(self):
        counts = validate_splits()
        self.assertGreaterEqual(counts["train_topics.jsonl"], 60)
        self.assertEqual(counts["eval_training_holdout.jsonl"], 24)
        self.assertEqual(counts["train_topics_v2_extra.jsonl"], 49)
        self.assertEqual(counts["eval_v2_holdout.jsonl"], 40)
    def test_parse_valid(self):
        self.assertEqual(parse('{"topics":["storage","memory"]}'),["storage","memory"])
    def test_parse_invalid(self):
        for value in ('{"topics":["delete_files"]}','{"topics":["summary","storage"]}',
                      '{"topics":["storage","storage"]}','{"topics":[]}','{"topics":["storage"],"action":"delete"}'):
            with self.assertRaises(ValueError):
                parse(value)
