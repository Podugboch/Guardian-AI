import os
import unittest
from unittest.mock import patch
from tests.test_conversation_api import ConversationApiTests, TOKEN

class OllamaApiTests(unittest.TestCase):
    def setUp(self):
        fixture = ConversationApiTests()
        fixture.setUp()
        self.client, self.payload, self.headers = fixture.client, fixture.payload, fixture.headers
    def test_model_disabled_by_default(self):
        with patch.dict(os.environ, {"GUARDIAN_DEV_TOKEN": TOKEN}, clear=True), patch("backend.main.OllamaPlanner") as planner:
            r = self.client.post("/v1/converse", json={**self.payload, "allow_model": True}, headers=self.headers)
            self.assertEqual(r.status_code, 200)
            self.assertEqual(r.json()["mode"], "local")
            planner.assert_not_called()
    def test_opt_in_local_provider(self):
        env = {"GUARDIAN_DEV_TOKEN": TOKEN, "GUARDIAN_MODEL_PROVIDER": "ollama"}
        with patch.dict(os.environ, env), patch("backend.main.OllamaPlanner") as planner, patch("backend.main.OpenAICompatiblePlanner") as external:
            planner.return_value.topics.return_value = ["storage", "memory"]
            r = self.client.post("/v1/converse", json={**self.payload, "allow_model": True}, headers=self.headers)
            self.assertEqual(r.status_code, 200)
            self.assertEqual(r.json()["mode"], "model_routed")
            external.assert_not_called()
    def test_no_cloud_fallback(self):
        env = {"GUARDIAN_DEV_TOKEN": TOKEN, "GUARDIAN_MODEL_PROVIDER": "ollama"}
        with patch.dict(os.environ, env), patch("backend.main.OllamaPlanner") as planner, patch("backend.main.OpenAICompatiblePlanner") as external:
            planner.return_value.topics.side_effect = TimeoutError()
            r = self.client.post("/v1/converse", json={**self.payload, "allow_model": True}, headers=self.headers)
            self.assertEqual(r.json()["mode"], "local")
            external.assert_not_called()
