import unittest
from dataclasses import replace
from intelligence.conversation import respond
from tests.test_diagnostics import BASE, NOW

class Planner:
    def __init__(self, result): self.result = result
    def topics(self, message, previous): return self.result

class ConversationTests(unittest.TestCase):
    def test_multiple_topics(self):
        result = respond("storage and RAM", BASE, NOW)
        self.assertEqual(result["topics"], ["storage", "memory"])
        self.assertIn("kernel-accessible", result["reply"])
        self.assertIn("filesystem", result["reply"])
    def test_followup(self):
        self.assertEqual(respond("what can I do", BASE, NOW, ("storage",))["topics"], ["storage"])
    def test_model_cannot_drop_requested_topic(self):
        result = respond("battery", BASE, NOW, planner=Planner(["storage"]))
        self.assertEqual(result["topics"], ["battery", "storage"])
        self.assertEqual(result["mode"], "model_routed")
    def test_unknown_tool_rejected(self):
        result = respond("storage", BASE, NOW, planner=Planner(["delete_files"]))
        self.assertEqual(result["mode"], "local")
        self.assertEqual(result["suggested_actions"], [])
    def test_stale(self):
        result = respond("battery", BASE, NOW+300001, planner=Planner(["battery"]))
        self.assertEqual(result["assessment"]["status"], "stale")
        self.assertEqual(result["topics"], [])
    def test_missing_is_not_zero(self):
        result = respond("battery", replace(BASE, battery_percent=None), NOW)
        self.assertIn("unavailable", result["reply"])
