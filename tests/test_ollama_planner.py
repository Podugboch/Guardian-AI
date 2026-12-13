import json
import unittest
from unittest.mock import patch, MagicMock
from intelligence.ollama_planner import OllamaPlanner, ENDPOINT
from intelligence.conversation import respond
from tests.test_diagnostics import BASE, NOW

def response(topics):
    return json.dumps({"done": True, "message": {"content": json.dumps({"topics": topics})}}).encode()

class OllamaTests(unittest.TestCase):
    def test_valid_response_and_request(self):
        with patch("intelligence.ollama_planner.urllib.request.build_opener") as build:
            opener = build.return_value
            opener.open.return_value.__enter__.return_value.read.return_value = response(["storage"])
            self.assertEqual(OllamaPlanner().topics("space", ()), ["storage"])
            req = opener.open.call_args.args[0]
            self.assertEqual(req.full_url, ENDPOINT)
            body = json.loads(req.data)
            self.assertEqual(body["model"], "gemma3:270m")
            self.assertFalse(body["stream"])
            self.assertNotIn("tools", body)
            self.assertIsNone(req.get_header("Authorization"))
    def test_summary_must_stand_alone(self):
        with patch("intelligence.ollama_planner.urllib.request.build_opener") as build:
            build.return_value.open.return_value.__enter__.return_value.read.return_value = response(["summary", "battery"])
            with self.assertRaises(ValueError):
                OllamaPlanner().topics("general check", ())
    def test_unknown_model(self):
        with self.assertRaises(ValueError):
            OllamaPlanner("remote-model:cloud")
    def test_invalid_action_rejected(self):
        with patch("intelligence.ollama_planner.urllib.request.build_opener") as build:
            build.return_value.open.return_value.__enter__.return_value.read.return_value = response(["delete_files"])
            with self.assertRaises(ValueError):
                OllamaPlanner().topics("space", ())
            result = respond("storage", BASE, NOW, planner=OllamaPlanner())
            self.assertEqual(result["mode"], "local")
            self.assertEqual(result["suggested_actions"], [])
    def test_local_failure_falls_back(self):
        with patch("intelligence.ollama_planner.urllib.request.build_opener") as build:
            build.return_value.open.side_effect = TimeoutError()
            self.assertEqual(respond("battery", BASE, NOW, planner=OllamaPlanner())["mode"], "local")
