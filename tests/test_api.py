import os
import time
import unittest
from dataclasses import asdict, replace
from unittest.mock import patch
from fastapi.testclient import TestClient
from backend.main import app
from tests.test_diagnostics import BASE

TOKEN = "test-only-token-" + "x" * 32

class ApiTests(unittest.TestCase):
    def setUp(self):
        self.client = TestClient(app)
        self.payload = asdict(replace(BASE, timestamp_ms=time.time_ns() // 1_000_000))
        self.headers = {"Authorization": "Bearer " + TOKEN}
    def test_unconfigured(self):
        with patch.dict(os.environ, {"GUARDIAN_DEV_TOKEN": ""}):
            self.assertEqual(self.client.post("/v1/diagnose", json=self.payload).status_code, 503)
    def test_authorization(self):
        with patch.dict(os.environ, {"GUARDIAN_DEV_TOKEN": TOKEN}):
            self.assertEqual(self.client.post("/v1/diagnose", json=self.payload).status_code, 401)
    def test_valid(self):
        with patch.dict(os.environ, {"GUARDIAN_DEV_TOKEN": TOKEN}):
            response = self.client.post("/v1/diagnose", json=self.payload, headers=self.headers)
            self.assertEqual(response.status_code, 200)
            self.assertEqual(response.json()["status"], "no_flags")
    def test_unknown_field(self):
        with patch.dict(os.environ, {"GUARDIAN_DEV_TOKEN": TOKEN}):
            response = self.client.post("/v1/diagnose", json={**self.payload, "extra": True}, headers=self.headers)
            self.assertEqual(response.status_code, 422)
