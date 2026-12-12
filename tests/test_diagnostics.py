import unittest
from dataclasses import replace
from intelligence.diagnostics import Telemetry, diagnose

NOW = 1_800_000_000_000
BASE = Telemetry(1, NOW, 60, 30.0, 20, 100, 4, 8, False, 0)

class DiagnosticsTests(unittest.TestCase):
    def test_normal_is_not_proof_of_security(self):
        result = diagnose(BASE, NOW)
        self.assertEqual(result["status"], "no_flags")
        self.assertIn("do not establish malware", result["summary"])
    def test_low_storage_boundary(self):
        self.assertEqual(diagnose(replace(BASE, storage_free_bytes=10), NOW)["findings"], [])
        self.assertEqual(diagnose(replace(BASE, storage_free_bytes=9), NOW)["findings"][0]["code"], "low_storage")
    def test_thermal_and_memory(self):
        result = diagnose(replace(BASE, thermal_status=3, low_memory=True), NOW)
        self.assertEqual({f["code"] for f in result["findings"]}, {"thermal_stress", "memory_pressure"})
    def test_missing(self):
        result = diagnose(replace(BASE, battery_percent=None, thermal_status=None), NOW)
        self.assertEqual(result["status"], "limited")
        self.assertIn("thermal", result["unknown"])
    def test_stale_and_future(self):
        for time in (NOW + 300001, NOW - 30001):
            self.assertEqual(diagnose(BASE, time)["status"], "stale")
    def test_invalid_values(self):
        for changes in ({"battery_percent": True}, {"storage_free_bytes": 101},
                        {"schema_version": 2}, {"thermal_status": -1},
                        {"battery_celsius": float("nan")}):
            with self.assertRaises(ValueError):
                replace(BASE, **changes)
    def test_low_charge(self):
        self.assertEqual(diagnose(replace(BASE, battery_percent=15), NOW)["findings"][0]["code"], "low_charge")

if __name__ == "__main__":
    unittest.main()
