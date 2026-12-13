import unittest
from guardianlm.optimize_nano import gate, SPLITS

class OptimizationTests(unittest.TestCase):
    def test_quality_gate(self):
        rows={SPLITS[0]:{"cases":40,"correct":36,"errors":0},
              SPLITS[1]:{"cases":24,"correct":21,"errors":0}}
        self.assertTrue(gate(rows))
        rows[SPLITS[0]]["correct"]=35
        self.assertFalse(gate(rows))
        rows[SPLITS[0]]["correct"]=36
        rows[SPLITS[1]]["errors"]=1
        self.assertFalse(gate(rows))
