"""Run synthetic public queries against one disposable Docker instance. No published ports."""
import hashlib
import json
import os
from pathlib import Path
import secrets
import subprocess
import sys
import time
from tempfile import TemporaryDirectory

PROBE = """
import json,sys,urllib.request
path,topic,key=sys.argv[1:]
data=json.dumps({'question':'查官方文档 '+topic}).encode() if topic else None
req=urllib.request.Request('http://127.0.0.1:18081'+path,data,
    {'Content-Type':'application/json','X-API-Key':key})
with urllib.request.urlopen(req, timeout=125) as r:
    print(r.read().decode())
"""


def docker(*args):
    result = subprocess.run(["docker", *args], text=True, capture_output=True)
    if result.returncode:
        raise RuntimeError("Docker operation failed " + args[0])
    return result.stdout


def verify(jar, offline=False):
    if not offline and not os.getenv("DASHSCOPE_API_KEY"):
        raise ValueError("DASHSCOPE_API_KEY required")
    name = "argus-public-" + secrets.token_hex(6)
    key = secrets.token_hex(24)
    containers = []
    cases = []
    digest = hashlib.sha256(jar.read_bytes()).hexdigest()

    def start(role, *opts):
        label = name + "-" + role
        docker("run", "--pull=never", "-d", "--name", label, *opts)
        containers.append(label)
        return label

    def request(path, topic=""):
        return docker("exec", probe, "python", "-c", PROBE, path, topic, key)

    docker("network", "create", *(["--internal"] if offline else []), name)
    snapshots = TemporaryDirectory(prefix="argus-docs-baseline-")
    try:
        probe = start("probe", "--network", name, "python:3.12-alpine", "sleep", "600")
        start("db", "--network", name, "--network-alias", "fixture-db", "--memory", "512m",
              "-e", "POSTGRES_USER=fixture", "-e", "POSTGRES_PASSWORD="+key, "postgres:16-alpine")
        env = dict(APP_API_KEY=key, ALERT_WEBHOOK_TOKEN=key, ALERTING_ENABLED="true",
                   ALERT_ANALYSIS_ENABLED="false", FEISHU_ENABLED="false", SESSION_STORE="memory",
                   MANAGEMENT_HEALTH_REDIS_ENABLED="false", SPRING_AI_MCP_CLIENT_ENABLED="false",
                   SPRING_MAIN_LAZY_INITIALIZATION="true", ARGUS_PUBLIC_DOCS_SEARCH="true",
                   ARGUS_PUBLIC_DOCS_SNAPSHOT_DIR="/snapshots",
                   ALERT_DATABASE_URL="jdbc:postgresql://fixture-db:5432/fixture",
                   ALERT_DATABASE_USERNAME="fixture", ALERT_DATABASE_PASSWORD=key)
        key_opts = ["-e", "DASHSCOPE_API_KEY=fixture-unroutable"] if offline else ["-e", "DASHSCOPE_API_KEY"]
        start("app", "--network", "container:"+probe, "-v", f"{jar}:/candidate.jar:ro",
              "--memory", "1200m", "-v", f"{snapshots.name}:/snapshots", *key_opts,
              *[arg for k,v in env.items() for arg in ("-e", k+"="+v)],
              "eclipse-temurin:17-jre", "java", "-Xmx640m", "-jar", "/candidate.jar",
              "--server.port=18081", "--server.address=127.0.0.1")
        for _ in range(75):
            try:
                if json.loads(request("/actuator/health"))["status"] == "UP":
                    break
            except RuntimeError:
                pass
            time.sleep(1)
        else:
            raise RuntimeError("App not ready")
        if offline:
            for path in ("/api/chat", "/api/chat_stream"):
                body=request(path,"PostgreSQL 16 锁等待")
                assert all(x in body for x in ("本地摘要", "联网搜索或官方正文暂不可用", "/16/explicit-locking.html"))
                assert "官方正文访问时间" not in body
                if path.endswith("stream"):
                    assert "done" in body
                cases.append(dict(path=path, topic="PostgreSQL 16 锁等待", source="unavailable with local fallback"))
        else:
            for path in ("/api/chat", "/api/chat_stream"):
                for topic, expected in [
                    ("Java 17 异步任务", ["百炼联网搜索", "官方正文访问时间", "https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/util/concurrent/CompletableFuture.html"]),
                    ("Java 17 线程池 traceId=fixture", ["未匹配公开主题"]),
                    ("Java 8 线程池", ["未匹配公开主题"]),
                    ("Java 17 异步任务、traceId=fixture", ["不在公开词表"]),
                ]:
                    body = request(path, topic)
                    if not all(term in body for term in expected):
                        states = [s for s in ("暂不可用","未找到","固定官方链接","百炼联网搜索","未匹配") if s in body]
                        raise AssertionError((path,topic,states))
                    if "stream" in path and "done" not in body.lower():
                        raise AssertionError("Missing SSE terminal")
                    cases.append(dict(path=path, topic=topic, verified=expected))
            body = request("/api/chat_stream", "Java 17 异步任务、线程池")
            for marker in ("主题 异步任务", "主题 线程池", "正文与上次核验一致", "done"):
                if marker not in body:
                    raise AssertionError("Missing multi-topic SSE marker " + marker)
            cases.append(dict(path="/api/chat_stream", topic="Java 17 异步任务、线程池", source="same-source comparison"))
            body = request("/api/chat","PostgreSQL 16 锁等待")
            label = next((v for v in ("百炼联网搜索","固定官方链接回查","本地摘要") if v in body), None)
            if not label or "https://www.postgresql.org/docs/16/" not in body:
                raise AssertionError("PG reference missing")
            cases.append(dict(path="/api/chat", topic="PostgreSQL 16 锁等待", source=label))
    finally:
        for label in reversed(containers):
            docker("rm", "-f", "-v", label)
        docker("network", "rm", name)
        snapshots.cleanup()
    print(json.dumps(dict(sha256=digest, cases=cases, cleaned=True), ensure_ascii=False, indent=2))


if __name__ == "__main__":
    verify(Path(sys.argv[1]).resolve(strict=True), "--offline" in sys.argv[2:])
