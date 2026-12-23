"""Check the sanitized Feishu push drill records without sending any messages."""
from datetime import datetime
import json
from pathlib import Path
import unittest


def read(name):
    return json.loads(Path(__file__).with_name(name).read_text(encoding="utf-8"))


class PushDrill(unittest.TestCase):
    def test_delivery(self):
        active, final = read("active.json"), read("final.json")
        self.assertEqual([a["state"] for a in active["prometheus"]], ["firing"])
        self.assertEqual([a["state"] for a in active["alertmanager"]], ["active"])
        self.assertEqual(active["event"][0]["status"], "firing")
        self.assertEqual(active["delivery"], final["delivery"][:2])
        event, = final["event"]
        self.assertTrue(event["drill"])
        self.assertEqual(event["id"], active["event"][0]["id"])
        self.assertEqual(event["status"], "resolved")
        self.assertEqual(event["analysis_status"], "succeeded")
        self.assertGreater(event["report_length"], 0)
        self.assertEqual(event["analysis_attempts"], 1)
        self.assertEqual([s["outcome"] for s in final["trace"] if s["stage"] == "webhook"],
                         ["firing", "resolved"])
        self.assertEqual([m["kind"] for m in final["delivery"]], ["firing", "analysis", "resolved"])
        times = []
        for message in final["delivery"]:
            self.assertEqual(message["attempts"], 1)
            self.assertEqual(message["event_id"], event["id"])
            times.append(datetime.fromisoformat(message["sent_at"]))
        self.assertLess(times[0], times[1])
        self.assertLess(times[1], datetime.fromisoformat(event["ends_at"]))
        self.assertLessEqual(datetime.fromisoformat(event["ends_at"]), times[2])

    def test_history_and_cleanup(self):
        final = read("final.json")
        self.assertEqual([r["kind"] for r in final["excluded"]], ["analysis", "firing", "resolved"])
        for row in final["excluded"]:
            self.assertTrue(row["resolved_drills"])
            self.assertEqual((row["events"], row["messages"]), (10, 10))
        self.assertEqual(final["checks"], dict(total_events=30, active_events=0,
                         previous_sent=38, new_sent=3, unsent=0, missing_jobs=0))
        self.assertTrue(final["enabled"] and final["same_config_except_switch"])
        self.assertEqual(final["app"], "UP")
        self.assertEqual(final["rules_sha256"], final["original_rules_sha256"])
        self.assertEqual((final["rules"], final["healthy_rules"]), (13, 13))
        self.assertEqual([t["health"] for t in final["targets"]], ["up"] * 5)
        self.assertEqual((final["alert_count"], final["AM_active"]), (0, 0))


if __name__ == "__main__":
    unittest.main()
