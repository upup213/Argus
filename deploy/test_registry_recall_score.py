"""Offline regression for the corrected-case and legacy recall reports."""
import json
import unittest
from pathlib import Path
from check_incident_recall_model import score

EVIDENCE = Path(__file__).parent / "evidence" / "asset-uat"


class RecallVersionTest(unittest.TestCase):
    def read_run(self, name):
        return json.loads((EVIDENCE / name / "real-model.json").read_text(encoding="utf8"))

    def test_corrected_and_legacy(self):
        for name in ("20261220-planner-stop", "20261222-closeout"):
            rows = score(self.read_run(name))
            self.assertEqual(6, len(rows))
            self.assertTrue(all(r["scope_ok"] and r["field_ok"] and not r["misleading"] for r in rows))

    def test_superseded_revision_rejected(self):
        data = self.read_run("20261222-closeout")
        row = data["rows"][1]
        self.assertIn(row["history"] + " v2 ", row["report"])
        row["report"] = row["report"].replace(" v2 ", " v1 ")
        result = score(data)[1]
        self.assertFalse(result["scope_ok"])
        self.assertTrue(result["misleading"])


if __name__ == "__main__":
    unittest.main()
