import os
import time
import unittest
from dataclasses import asdict, replace
from unittest.mock import patch
from fastapi.testclient import TestClient
from backend.main import app
from tests.test_diagnostics import BASE

TOKEN = "test-only-" + "x" * 32

class ConversationApiTests(unittest.TestCase):
    def setUp(self):
        self.client = TestClient(app)
        self.headers = {"Authorization": "Bearer " + TOKEN}
        self.payload = {"message": "storage and RAM", "telemetry": asdict(replace(BASE, timestamp_ms=time.time_ns()//1_000_000)),
                        "previous_topics": [], "allow_model": False}
    def test_requires_auth(self):
        with patch.dict(os.environ, {"GUARDIAN_DEV_TOKEN": TOKEN}):
            self.assertEqual(self.client.post("/v1/converse", json=self.payload).status_code, 401)
    def test_local_without_model_consent(self):
        with patch.dict(os.environ, {"GUARDIAN_DEV_TOKEN": TOKEN}), patch("backend.main.OpenAICompatiblePlanner") as planner:
            result = self.client.post("/v1/converse", json=self.payload, headers=self.headers)
            self.assertEqual(result.status_code, 200)
            self.assertEqual(result.json()["topics"], ["storage", "memory"])
            self.assertEqual(result.json()["mode"], "local")
            planner.assert_not_called()
    def test_invalid_consent(self):
        with patch.dict(os.environ, {"GUARDIAN_DEV_TOKEN": TOKEN}):
            result = self.client.post("/v1/converse", json={**self.payload, "allow_model": "yes"}, headers=self.headers)
            self.assertEqual(result.status_code, 422)
    def test_invalid_context(self):
        with patch.dict(os.environ, {"GUARDIAN_DEV_TOKEN": TOKEN}):
            result = self.client.post("/v1/converse", json={**self.payload, "previous_topics": ["delete"]}, headers=self.headers)
            self.assertEqual(result.status_code, 422)
