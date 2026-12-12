import unittest
from intelligence.conversation import respond
from intelligence.device_tools import evidence_for
from tests.test_diagnostics import BASE, NOW

class DeviceToolsTests(unittest.TestCase):
    def test_evidence_from_measurement(self):
        r = respond("storage and RAM", BASE, NOW)
        self.assertEqual(r["evidence"]["storage"]["filesystem_free_bytes"], BASE.storage_free_bytes)
        self.assertEqual(r["evidence"]["memory"]["kernel_accessible_bytes"], BASE.memory_total_bytes)
        self.assertEqual(r["suggested_actions"], [])
    def test_no_security_verdict(self):
        self.assertEqual(evidence_for("security", BASE), {"malware_status": "unknown"})
    def test_reject_unknown_tool(self):
        with self.assertRaises(ValueError):
            evidence_for("delete_files", BASE)
    def test_no_stale_evidence(self):
        self.assertEqual(respond("storage", BASE, NOW + 300001)["evidence"], {})
