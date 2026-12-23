"""Offline consistency checks for the 2026-12-23 hybrid rollout, without credentials."""
import json
from collections import Counter
from pathlib import Path


def rows(filename):
    path = Path(__file__).parent / filename
    return [json.loads(line) for line in path.read_text(encoding="utf-8").splitlines()]


def verify():
    cases = rows("cases.jsonl")
    logs = rows("terminals.jsonl")
    browser = json.loads(Path(__file__).with_name("browser.json").read_text(encoding="utf-8"))
    assert len(cases) == 28 and len(logs) == 33
    assert len({log["trace_id"] for log in logs}) == len(logs)
    assert [log["trace_id"] for log in logs] == (
        [c["trace"] for c in cases] + browser["reader"]["traces"] + browser["investigator"]["traces"]
    )
    for log in logs:
        assert log["outcome"] == "COMPLETE" and log["http_status"] == "200"
        assert (log["async_worker"] == "true") == log["path"].endswith("_stream")
        assert log["route"] != "UNCLASSIFIED"
    summaries = 0
    for number, (case, log) in enumerate(zip(cases, logs), 1):
        assert log["path"] == "/api/" + case["mode"]
        calls = Counter(step.split("@")[0].lower() for step in case.get("steps") or [])
        for key in ("model", "planner", "executor", "prometheus", "loki"):
            assert calls[key] == int(log[key]), (number, key)
        if case["tools"]:
            summaries += 1
            assert "模型归纳" in case["path"], number
            assert case["sources"] and all(1 <= i <= len(case["tools"]) for i in case["sources"])
        if number in (7, 8, 9, 10, 11, 13, 17, 18, 26):
            assert not any(calls[k] for k in ("planner", "executor", "prometheus", "loki"))
        if number in (10, 13, 26):
            assert not calls
        if number in (15, 21):
            assert "HOST_SERVICE" in case["answer"]
            cited = {case["tools"][i - 1] for i in case["sources"]}
            assert {"ASSET/deployment-seckill-01", "TOPOLOGY/deployment-seckill-01"} <= cited
            for service in ("mysql", "rabbitmq", "redis"):
                assert f"STATUS/deployment-{service}-01" in cited
            assert calls["prometheus"] == 6
        if number in (14, 27, 28):
            assert calls["planner"] and calls["executor"] and calls["prometheus"]
    assert cases[10]["options"] == 4 and "已恢复调查" in cases[11]["path"]
    assert summaries == 20 and int(logs[26]["loki"]) > 0
    assert not browser["reader"]["errors"] and not browser["investigator"]["errors"]
    assert browser["reader"]["encryptedReload"] and browser["investigator"]["dependencies"]
    assert browser["investigator"]["ask"]
    print(f"PASS {len(cases)} API requests, {summaries} model summaries, {len(logs)} terminal records")


if __name__ == "__main__":
    if not __debug__:
        raise SystemExit("Run Python without -O to enable assertions.")
    verify()
