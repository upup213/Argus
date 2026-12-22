"""Run only in the disposable argus-memory-test environment, from /opt/argus."""
import datetime
import json
import subprocess
import uuid
from pathlib import Path
from urllib.request import Request, urlopen
from urllib.error import HTTPError

container = json.loads(subprocess.check_output(["docker", "inspect", "argus-memory-test"]))[0]
assert "ALERT_DATABASE_URL=jdbc:postgresql://db:5432/argus_memory_1217" in container["Config"]["Env"]
assert "ALERTING_ANALYSIS_ENABLED=false" in container["Config"]["Env"]
host = container["NetworkSettings"]["Networks"]["argus_default"]["IPAddress"]
key = next(s.split("=", 1)[1] for s in Path("app.env").read_text().splitlines() if s.startswith("APP_API_KEY="))


def api(path, body=None, expected=200, auth=True):
    headers = {"Content-Type": "application/json"}
    if path == "alerts":
        headers["Authorization"] = "Bearer " + Path("token").read_text().strip()
    elif auth:
        headers["X-API-Key"] = key
    req = Request(f"http://{host}:9900/api/{path}", json.dumps(body).encode() if body else None, headers)
    try:
        response = urlopen(req, timeout=8)
    except HTTPError as error:
        assert error.code == expected, (path, error.code, expected)
        return
    assert response.status == expected, (path, response.status, expected)
    return json.load(response)["data"]


name = "MemoryTest" + uuid.uuid4().hex
start = datetime.datetime.now(datetime.timezone.utc) - datetime.timedelta(minutes=10)


def event(offset, env="test", drill="false", status="firing"):
    payload = {"labels": {"alertname": name, "job": "seckill", "instance": "test01",
                          "environment": env, "drill": drill}, "status": status,
               "startsAt": (start + datetime.timedelta(seconds=offset)).isoformat()}
    if status == "resolved":
        payload["endsAt"] = datetime.datetime.now(datetime.timezone.utc).isoformat()
    return "incidents/" + api("alerts", {"alerts": [payload]}, 202)["eventIds"][0]


a, b, other, drill, missing = event(0), event(1), event(2, "other"), event(3, drill="true"), event(4, "")
review = dict(errorCode="TimeoutError", cause="pool", appliesWhen="pending", remedy="release", verification="ok")


def change(path, version, action, expected=200, **fields):
    return api(path + "/changes", dict(version=version, actor="tester", action=action,
                                      reason="isolated test", **fields), expected)


api(a, expected=401, auth=False)
assert b.split("/")[1] in api(a)["suggestions"]
change(a, 0, "MERGE", memberId=b.split("/")[1])
assert len(api(b)["events"]) == 2
assert all("evidenceChain" in item for item in api(b)["events"])
assert "演练" in api(drill)["reviewDraft"]
assert "待人工确认" in api(a)["reviewDraft"]
change(a, 1, "SPLIT", memberId=b.split("/")[1])
assert len(api(b)["events"]) == 1 and len(api(a)["history"]) == 2
assert event(0, status="resolved") == a
assert not api(b + "/memory")
change(drill, 0, "CONFIRM", 409, **review)
change(missing, 0, "CONFIRM", 409, **review)
change(a, 2, "CONFIRM", **review)
assert "已人工确认" in api(a)["reviewDraft"]
change(a, 2, "CORRECT", 409, **review)
assert api(b + "/memory?errorCode=TimeoutError")[0]["cause"] == "pool"
assert not api(other + "/memory") and not api(drill + "/memory")
change(a, 3, "CORRECT", **dict(review, cause="redis"))
matches = api(b + "/memory")
assert len(matches) == 1 and matches[0]["cause"] == "redis" and matches[0]["version"] == 4
change(a, 4, "REVOKE")
assert not api(b + "/memory") and api(a)["version"] == 5
assert api(a)["events"][0]["event"]["status"] == "resolved"
assert "已撤销" in api(a)["reviewDraft"]
timeline = api(a)["timeline"]
assert {"alert", "resolved", "CORRECT", "REVOKE"}.issubset({t["kind"] for t in timeline})
assert [t["at"] for t in timeline] == sorted(t["at"] for t in timeline)
print("PASS", a)
