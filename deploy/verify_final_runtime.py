"""Run on the test host, in /opt/argus. Read-only. Pass the two browser trace IDs in SSE, chat order."""
import json
import re
import subprocess
import sys
import urllib.request
import urllib.error
from pathlib import Path


def command(*args):
    return subprocess.check_output(args, timeout=25).decode()


def container(name):
    return json.loads(command("docker", "inspect", "argus-" + name + "-1"))[0]


def get(url, headers=None):
    with urllib.request.urlopen(urllib.request.Request(url, headers=headers or {}), timeout=12) as r:
        return r.read().decode()


def url(service, port):
    ip = container(service)["NetworkSettings"]["Networks"]["argus_default"]["IPAddress"]
    return "http://" + ip + ":" + str(port)


def main(traces):
    if len(set(traces)) != 2 or len(traces) != 2 or not all(re.fullmatch("[a-f0-9-]{36}", t) for t in traces):
        raise ValueError("Expected SSE and chat trace IDs")
    app = container("app")
    env = dict(x.split("=", 1) for x in app["Config"]["Env"])
    api = "http://127.0.0.1:9900"
    config = dict(x.split("=", 1) for x in Path("assets-51.properties").read_text().splitlines() if "=" in x)
    headers = {"X-API-Key": env["APP_API_KEY"], "X-Asset-User": "real-reader",
               "X-Asset-Token": config["argus.assets.users.real-reader.token"]}
    sha = command("docker", "exec", "argus-app-1", "sha256sum", "/app.jar").split()[0]
    assert sha == command("sha256sum", "app.jar").split()[0]
    assert json.loads(get(api + "/actuator/health", headers))["status"] == "UP"
    assert env["FEISHU_ENABLED"] == "false"
    print("active JAR", sha, "health UP, Feishu off")
    profile = json.loads(get(api + "/api/assets/profile", headers))
    assert not any(profile[k] for k in ("writer", "admin", "investigate"))
    for path in ["assets/users", "workspace/models", "workspace/events?env=denied", "workspace/proposals?env=verified-51"]:
        try:
            get(api + "/api/" + path, headers)
            raise AssertionError(path)
        except urllib.error.HTTPError as e:
            assert e.code == 403, (path, e.code)
    print("reader access and 4 denied requests PASS")
    logs = subprocess.check_output(["docker", "logs", "argus-app-1"], stderr=subprocess.STDOUT, timeout=25).decode().splitlines()
    for trace, path in zip(traces, ["chat_stream", "chat"]):
        marker = "argus_request_evidence trace_id=" + trace + " "
        lines = [line.split(marker)[1] for line in logs if marker in line]
        assert len(lines) == 1 and lines[0].startswith("path=/api/" + path + " route=ASSET http_status=200 outcome=COMPLETE ")
        assert "async_worker=" + str(path.endswith("stream")).lower() + " model=0 planner=0 executor=0 prometheus=0 loki=0" in lines[0]
        print(trace, lines[0])
    metrics = get(api + "/actuator/prometheus", headers)
    assert "argus_alert_queue_pending 0.0" in metrics
    prom = url("prometheus", 9090)
    targets = json.loads(get(prom + "/api/v1/targets"))["data"]["activeTargets"]
    rules = [r for g in json.loads(get(prom + "/api/v1/rules"))["data"]["groups"] for r in g["rules"]]
    assert len(targets) >= 5 and all(t["health"] == "up" for t in targets)
    assert any(t["labels"].get("instance") == "seckill-01" and t["labels"].get("argus_env") == "verified-51" for t in targets)
    assert rules and all(r["health"] == "ok" for r in rules)
    print("targets up", len(targets), "rules healthy", len(rules), "active alerts",
          len(json.loads(get(prom + "/api/v1/alerts"))["data"]["alerts"]))
    assert get(url("loki", 3100) + "/ready").strip() == "ready"
    print("Loki ready, pending gauge zero")
    result = command("docker", "exec", "argus-db-1", "psql", "-XAt", "-U", "argus", "-d", "argus", "-c",
                     "select count(*),count(distinct event_key),count(*) filter(where status='resolved'),"
                     "count(*) filter(where analysis_status='succeeded'),count(*) filter(where analysis_status='failed') from alert_events")
    print("events|unique keys|resolved|analysis succeeded|failed", result.strip())


if __name__ == "__main__":
    main(sys.argv[1:])
