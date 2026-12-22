"""Verify managed-manual backfill and cache refresh in two isolated Argus instances.

Run on the Docker host with a candidate JAR. The Ollama suite needs a model store.
The DashScope suite needs outbound HTTPS and uses only the bundled synthetic fixtures.
Both use disposable PostgreSQL and publish no ports.
"""
import argparse
import hashlib
import json
import os
import pathlib
import secrets
import statistics
import subprocess
import time
import urllib.parse
import uuid


def evaluate_chinese(fixture, draft, publish, search, call, a, b):
    documents = fixture["documents"]
    queries = fixture["queries"]
    assert documents and queries and all(q[0] in documents for q in queries)
    versions = {name: publish(name, draft(name, text, exact=True), 0)["activeVersion"]
                for name, text in documents.items()}
    # Publish an exact copy of a query to another environment as a positive control.
    control_query = queries[0][1]
    shadow_version = draft("shadow-control", control_query, exact=True, env="shadow")
    publish("shadow-control", shadow_version, 0, env="shadow")
    modes = ("bm25", "vector", "hybrid")
    rows = {mode: [] for mode in modes}
    invalid = []

    def check(hits, allowed, label):
        for hit in hits:
            name = hit["id"]
            if name not in allowed or hit["version"] != allowed[name][0] or hit["content"] != allowed[name][1]:
                invalid.append({"check": label, "id": name, "version": hit["version"]})

    allowed = {name: (versions[name], text) for name, text in documents.items()}
    for mode in modes:
        shadow = search(a, control_query, mode, env="shadow")
        assert shadow and shadow[0]["id"] == "shadow-control", (mode, shadow)
        search(a, control_query, mode, status=403, env="forbidden")
        for target, query, group in queries:
            hits = search(b, query, mode, limit=3)
            check(hits, allowed, mode)
            ids = [h["id"] for h in hits]
            rows[mode].append({"target": target, "query": query, "group": group,
                               "returned": ids, "rank": ids.index(target) + 1 if target in ids else None})

    target, query, _ = queries[0]
    replacement_text = documents[target] + " 新版操作前先确认环境和服务。"
    replacement = draft(target, replacement_text, exact=True)
    publish(target, replacement, 1)
    allowed[target] = (replacement, replacement_text)
    for mode in modes:
        check(search(b, query, mode), allowed, mode + "-replaced")
    call(a, f"/api/manuals/{target}/active?env=lab&expected=2", "DELETE")
    del allowed[target]
    for mode in modes:
        check(search(b, query, mode), allowed, mode + "-withdrawn")
    assert not invalid, invalid
    summary = {}
    for mode, items in rows.items():
        groups = {"all": items}
        groups.update({group: [item for item in items if item["group"] == group]
                       for group in sorted({item["group"] for item in items})})
        summary[mode] = {group: {"queries": len(selected),
                                 "hit1": sum(item["rank"] == 1 for item in selected),
                                 "hit3": sum(item["rank"] is not None for item in selected)}
                         for group, selected in groups.items()}
    return {"summary": summary, "queries": rows, "invalidCitations": invalid,
            "crossEnvironmentControlsPassed": len(modes), "withdrawalModesChecked": len(modes)}


def command(*args):
    result = subprocess.run(args, text=True, capture_output=True, timeout=90)
    if result.returncode:
        # Do not surface command arguments containing fixture credentials.
        raise subprocess.CalledProcessError(result.returncode, args[:2])
    return result.stdout.strip()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", type=pathlib.Path, required=True)
    parser.add_argument("--models", type=pathlib.Path)
    parser.add_argument("--ollama-image", help="Preloaded Ollama image")
    parser.add_argument("--dashscope", action="store_true", help="Evaluate DashScope with bundled fixtures")
    parser.add_argument("--zh-fixture", type=pathlib.Path, help="Run Chinese retrieval evaluation after KB-07")
    parser.add_argument("--holdout", type=pathlib.Path, help="Add independent queries and compare embeddings")
    parser.add_argument("--qwen-digest", help="Expected full qwen3-embedding:0.6b manifest SHA-256")
    parser.add_argument("--joint-chat", action="store_true", help="Check granted and denied chat citations on both HTTP routes")
    args = parser.parse_args()
    if args.joint_chat and not args.dashscope:
        parser.error("--joint-chat requires --dashscope")
    if args.dashscope and (args.models or args.ollama_image or args.zh_fixture or args.holdout or args.qwen_digest):
        parser.error("--dashscope uses only the bundled synthetic fixtures")
    if args.dashscope and not os.getenv("DASHSCOPE_API_KEY"):
        parser.error("--dashscope requires DASHSCOPE_API_KEY in the process environment")
    if not args.dashscope and not (args.models and args.ollama_image):
        parser.error("Ollama evaluation requires --models and --ollama-image")
    if args.holdout and (not args.zh_fixture or not args.qwen_digest
                         or len(args.qwen_digest) != 64
                         or any(c not in "0123456789abcdef" for c in args.qwen_digest)):
        parser.error("--holdout requires --zh-fixture and a full lowercase --qwen-digest")
    jar = args.jar.resolve(strict=True)
    models = args.models.resolve(strict=True) if args.models else None
    if models is not None and not models.is_dir():
        parser.error("Model store must be a directory")
    release = "argus-kb07-" + uuid.uuid4().hex[:12]
    containers = []
    cases = []
    evaluation = None
    comparison = None
    elapsed = 0
    a, b = 18081, 18082
    key, token, password = (secrets.token_hex(24) for _ in range(3))
    model = "all-minilm:22m"
    model_sha = "1b226e2802dbb772b5fc32a58f103ca1804ef7501331012de126ab22f67475ef"
    probe_code = """
import json, sys, time, urllib.error, urllib.request
port, path, method, body, key, token = sys.argv[1:]
req = urllib.request.Request('http://127.0.0.1:' + port + path,
    None if body == 'null' else body.encode(),
    {'X-API-Key': key, 'X-Asset-User': 'fixture', 'X-Asset-Token': token,
     'Content-Type': 'application/json'}, method=method)
try:
    start = time.perf_counter()
    with urllib.request.urlopen(req, timeout=25) as r:
        raw = r.read()
        body = raw.decode() if path == '/api/chat_stream' else json.loads(raw or 'null')
        print(json.dumps([r.status, body, round((time.perf_counter()-start)*1000, 2)]))
except urllib.error.HTTPError as error:
    print(json.dumps([error.code, None, round((time.perf_counter()-start)*1000, 2)]))
"""

    def create(suffix, *opts):
        name = release + "-" + suffix
        command("docker", "run", "--pull=never", "-d", "--name", name, *opts)
        containers.append(name)
        return name

    def remove(name):
        command("docker", "rm", "-f", "-v", name)
        containers.remove(name)

    def request(port, path, method="GET", body=None):
        nonlocal elapsed
        status, result, elapsed = json.loads(command("docker", "exec", probe, "python", "-c", probe_code,
                                                     str(port), path, method, json.dumps(body), key, token))
        return [status, result]

    def call(port, path, method="GET", body=None, status=200):
        actual, result = request(port, path, method, body)
        if actual != status:
            raise AssertionError(f"{port} {method} {path}: expected {status}, got {actual}")
        return result

    def wait(label, predicate, seconds=75, retry_errors=False):
        deadline = time.monotonic() + seconds
        while time.monotonic() < deadline:
            if retry_errors:
                try:
                    if predicate():
                        return
                except subprocess.CalledProcessError:
                    pass
            elif predicate():
                return
            time.sleep(1)
        raise RuntimeError(f"{label} did not become ready")

    def app(port, revision=None, selected_model="all-minilm:22m", dimension=384):
        props = {
            "argus": {"assets": {"users": {"fixture": {
                "token": token, "writer": True, "environments": ["lab", "shadow"]
            }}}}
        }
        env = {
            "APP_API_KEY": key, "ALERT_WEBHOOK_TOKEN": key,
            "DASHSCOPE_API_KEY": "isolated-no-provider-call",
            "SPRING_APPLICATION_JSON": json.dumps(props),
            "ALERTING_ENABLED": "true", "ALERT_ANALYSIS_ENABLED": "false", "FEISHU_ENABLED": "false",
            "ALERT_DATABASE_URL": "jdbc:postgresql://fixture-db:5432/fixture",
            "ALERT_DATABASE_USERNAME": "fixture", "ALERT_DATABASE_PASSWORD": password,
            "SESSION_STORE": "memory", "MANAGEMENT_HEALTH_REDIS_ENABLED": "false",
            "SPRING_AI_MCP_CLIENT_ENABLED": "false", "SPRING_MAIN_LAZY_INITIALIZATION": "true",
        }
        if revision:
            env.update(ARGUS_MANUAL_VECTOR_ENVIRONMENTS="lab,shadow", ARGUS_MANUAL_VECTOR_MODEL=selected_model,
                       ARGUS_MANUAL_VECTOR_PORT="11434", ARGUS_MANUAL_VECTOR_REVISION=revision,
                       ARGUS_MANUAL_VECTOR_DIMENSION=str(dimension),
                       ARGUS_MANUAL_VECTOR_MINIMUM_COSINE="0.35")
        opts = [arg for item in env.items() for arg in ("-e", "=".join(item))]
        if args.dashscope and revision:
            # Replace the value with Docker's environment passthrough. Don't put the key on argv.
            opts = [arg for item in env.items() if item[0] != "DASHSCOPE_API_KEY"
                    for arg in ("-e", "=".join(item))]
            opts += ["-e", "DASHSCOPE_API_KEY", "-e", "ARGUS_MANUAL_VECTOR_PROVIDER=dashscope",
                     "-e", "ARGUS_MANUAL_VECTOR_DASHSCOPE_HOST"]
        name = create(str(port), "--network", "container:" + anchor, "-v", f"{jar}:/candidate.jar:ro",
                      "--memory", "1200m", *opts, "eclipse-temurin:17-jre", "java", "-Xmx640m",
                      "-jar", "/candidate.jar", f"--server.port={port}", "--server.address=127.0.0.1")
        def healthy():
            status, body = request(port, "/actuator/health")
            return status == 200 and body.get("status") == "UP"

        wait(f"application {port}", healthy,
             retry_errors=True)
        return name

    def draft(manual, term, exact=False, env="lab"):
        return call(a, f"/api/manuals/{manual}/versions?env={env}", "POST",
                    {"title": manual, "markdown": term if exact else f"{term} connection pool runbook"})

    def publish(manual, version, expected, status=200, env="lab"):
        return call(a, f"/api/manuals/{manual}/active?env={env}&expected={expected}&version={version}",
                    "PUT", status=status)

    def search(port, term, mode="bm25", status=200, env="lab", limit=5):
        query = urllib.parse.urlencode(dict(env=env, query=term, mode=mode, limit=limit))
        return call(port, "/api/manuals/search?" + query, status=status)

    def verify(port, term, expected, mode="bm25"):
        hits = search(port, term, mode)
        # Vector and hybrid retrieval may return another semantically relevant manual.
        ids = {(hit["id"], hit["version"]) for hit in hits}
        if mode == "bm25":
            assert ids == expected, (port, term, mode, ids)
        else:
            assert expected <= ids, (port, term, mode, ids)
        return ids

    def compare(fixture, holdout, expected):
        # Warm the provider and keyword cache with the same query for each model.
        query = fixture["queries"][0][1]
        by_mode = {}
        for mode in ("bm25", "vector", "hybrid"):
            positive = search(a, query, mode, env="shadow")
            assert positive and positive[0]["id"] == "shadow-control", mode
            search(b, query, mode, status=403, env="forbidden")
            assert search(b, query, mode)
            rows = []
            for target, text, group in fixture["queries"] + holdout["queries"] + [
                    [None, text, "无匹配"] for text in holdout["noAnswer"]]:
                hits = search(b, text, mode, limit=3)
                for hit in hits:
                    name = hit["id"]
                    assert name in expected and hit["version"] == expected[name], (mode, name)
                    assert hit["content"] == fixture["documents"][name], (mode, name)
                ids = [hit["id"] for hit in hits]
                rows.append(dict(target=target, query=text, group=group, returned=ids,
                                 rank=ids.index(target) + 1 if target in ids else None, ms=elapsed))
            rollup = {}
            for group in sorted({row["group"] for row in rows}):
                selected = [row for row in rows if row["group"] == group]
                rollup[group] = dict(queries=len(selected), hit1=sum(row["rank"] == 1 for row in selected),
                                     hit3=sum(row["rank"] is not None for row in selected),
                                     nonEmpty=sum(bool(row["returned"]) for row in selected))
            ordered = sorted(row["ms"] for row in rows)
            by_mode[mode] = dict(summary=rollup, rows=rows, medianMs=statistics.median(ordered),
                                 p95Ms=ordered[(95 * len(ordered) + 99) // 100 - 1])
        return by_mode

    def cloud_suite():
        fixtures = pathlib.Path(__file__).resolve().parent / "fixtures"
        fixture = json.loads((fixtures / "manual_search_zh.json").read_text(encoding="utf-8"))
        holdout = json.loads((fixtures / "manual_search_zh_holdout.json").read_text(encoding="utf-8"))
        old = app(a)
        first = "cloud-backfill"
        content = fixture["documents"][fixture["queries"][0][0]]
        original = publish(first, draft(first, content, exact=True), 0)
        remove(old)
        app(a, "dashscope-v4-1024", "text-embedding-v4", 1024)
        app(b, "dashscope-v4-1024", "text-embedding-v4", 1024)
        query = fixture["queries"][0][1]
        search(b, query, "vector", status=409)
        assert publish(first, original["activeVersion"], original["generation"]) == original
        verify(b, content, {(first, original["activeVersion"])}, "vector")
        cases.append("same-version cloud backfill is visible to the other instance")
        call(a, f"/api/manuals/{first}/active?env=lab&expected=1", "DELETE")
        # Use a distinct test ID for the backfill so the shared fixture starts at generation zero.
        return fixture, holdout

    def check_chat():
        name = "joint-chat"
        def version(marker, expected):
            content = "connection pool docs " + marker
            return publish(name, draft(name, content, exact=True), expected)["activeVersion"]

        original = version("argusoldmarker", 0)
        def ask(port, path, env, marker):
            return json.dumps(call(port, path, "POST", {"question": "查手册 环境=" + env + " " + marker}), ensure_ascii=False)

        for port, path in ((a, "/api/chat"), (b, "/api/chat_stream")):
            answer = ask(port, path, "lab", "argusoldmarker")
            assert "argusoldmarker" in answer and f"版本 {original}" in answer
            assert "请检查手册环境权限" in ask(port, path, "forbidden", "argusoldmarker")
            if path.endswith("stream"):
                assert "done" in answer
        active = version("argusnewmarker", 1)
        for port, path in ((a, "/api/chat"), (b, "/api/chat_stream")):
            answer = ask(port, path, "lab", "argusnewmarker")
            assert "argusnewmarker" in answer and f"版本 {active}" in answer and "argusoldmarker" not in answer
            assert "没有匹配内容" in ask(port, path, "lab", "argusoldmarker")
        call(a, f"/api/manuals/{name}/active?env=lab&expected=2", "DELETE")
        for port, path in ((a, "/api/chat"), (b, "/api/chat_stream")):
            assert "没有匹配内容" in ask(port, path, "lab", "argusnewmarker")
        cases.append("chat and SSE current citations, withdrawn result, and denied environment")

    network = False
    try:
        command("docker", "network", "create", *([] if args.dashscope else ["--internal"]), release)
        network = True
        db = create("db", "--network", release, "--network-alias", "fixture-db", "--memory", "512m",
                    "-e", "POSTGRES_USER=fixture", "-e", "POSTGRES_DB=fixture",
                    "-e", "POSTGRES_PASSWORD=" + password, "postgres:16-alpine")
        wait("database", lambda: command("docker", "exec", db, "pg_isready", "-h", "127.0.0.1",
                                         "-U", "fixture", "-d", "fixture").endswith("accepting connections"),
             retry_errors=True)
        if args.dashscope:
            anchor = probe = create("probe", "--network", release, "--memory", "128m",
                                    "python:3.12-alpine", "sleep", "3600")
            fixture, holdout = cloud_suite()
            evaluation = evaluate_chinese(fixture, draft, publish, search, call, a, b)
            first = fixture["queries"][0][0]
            publish(first, draft(first, fixture["documents"][first], exact=True), 3)
            state = call(a, "/api/manuals?env=lab")
            expected = {row["id"]: row["activeVersion"] for row in state if row["activeVersion"] is not None}
            assert expected.keys() == fixture["documents"].keys()
            comparison = dict(dashscope=compare(fixture, holdout, expected), minimumCosine=0.35,
                              checkedCitationAndEnvironmentIsolation=True)
            cases.append("cloud dual-instance version switch, withdrawal, citation and permissions")
            if args.joint_chat:
                check_chat()
        else:
            ollama = create("ollama", "--network", release, "--memory", "3g" if args.holdout else "1200m", "--cpus", "1.5",
                            "-v", f"{models}:/models:ro", "-e", "OLLAMA_MODELS=/models", "-e",
                            "OLLAMA_NO_CLOUD=1", "-e", "OLLAMA_HOST=127.0.0.1:11434", args.ollama_image, "serve")
            anchor = ollama
            probe = create("probe", "--network", "container:" + ollama, "--memory", "128m",
                           "python:3.12-alpine", "sleep", "3600")
            wait("Ollama", lambda: request(11434, "/api/tags")[0] == 200, retry_errors=True)
            actual = {v["name"]: v["digest"] for v in call(11434, "/api/tags")["models"]}
            assert actual.get(model) == model_sha, actual
            if args.holdout:
                assert actual.get("qwen3-embedding:0.6b") == args.qwen_digest, actual

            old_app = app(a)
            first = draft("first", "alphaseed")
            second = draft("second", "betaseed")
            publish("first", first, 0)
            publish("second", second, 0)
            before = call(a, "/api/manuals?env=lab")
            def index_counts():
                return command("docker", "exec", db, "psql", "-U", "fixture", "-d", "fixture", "-Atc",
                               "SELECT (SELECT count(*) FROM knowledge_manual_audit),"
                               "(SELECT count(*) FROM knowledge_manual_vector)")

            assert index_counts() == "2|0"
            remove(old_app)
            app_a = app(a, model_sha)
            app_b = app(b, model_sha)
            for node in (a, b):
                verify(node, "alphaseed", {("first", first)})
                search(node, "alphaseed", "vector", 409)
            cases.append("existing manuals: keyword available and vector reports missing index")

            publish("first", first, 1)
            search(b, "alphaseed", "hybrid", 409)
            publish("second", second, 0, 409)
            assert call(b, "/api/manuals?env=lab") == before
            assert index_counts() == "2|1"
            publish("second", second, 1)
            assert index_counts() == "2|2"
            for node in (a, b):
                assert call(node, "/api/manuals?env=lab") == before
                for mode in ("vector", "hybrid"):
                    verify(node, "alphaseed connection pool runbook", {("first", first)}, mode)
            cases.append("partial backfill, stale-generation rejection, retry and unchanged published state")

            newest = draft("first", "gammanew")
            publish("first", newest, 1)
            for node in (b, a):
                verify(node, "alphaseed", set())
                verify(node, "gammanew", {("first", newest)})
                for mode in ("vector", "hybrid"):
                    assert ("first", first) not in verify(node, "gammanew connection pool runbook",
                                                          {("first", newest)}, mode)
            call(a, "/api/manuals/first/active?env=lab&expected=2", "DELETE")
            for node in (b, a):
                verify(node, "gammanew", set())
                for mode in ("vector", "hybrid"):
                    assert all(id_ != "first" for id_, _ in verify(node, "gammanew", set(), mode))
            cases.append("warmed caches on both instances reject superseded and withdrawn versions")

            # Change the configured index revision while keeping the same verified test model.
            # This checks compatibility and reindexing, without claiming a second model was evaluated.
            next_revision = "test-" + model_sha
            remove(app_a)
            remove(app_b)
            app_a = app(a, next_revision)
            app_b = app(b, next_revision)
            for node in (a, b):
                search(node, "betaseed", "vector", 409)
                verify(node, "betaseed", {("second", second)})
            publish("second", second, 1)
            publish("first", first, 3)
            for node in (b, a):
                verify(node, "alphaseed", {("first", first)})
                verify(node, "alphaseed connection pool runbook", {("first", first)}, "hybrid")
            cases.append("index revision compatibility, same-version rebuild and rollback to historical manual")
            if args.zh_fixture:
                for manual, generation in (("first", 4), ("second", 1)):
                    call(a, f"/api/manuals/{manual}/active?env=lab&expected={generation}", "DELETE")
                fixture = json.loads(args.zh_fixture.read_text(encoding="utf-8"))
                evaluation = evaluate_chinese(fixture, draft, publish, search, call, a, b)
            if args.holdout:
                holdout = json.loads(args.holdout.read_text(encoding="utf-8"))
                restored = fixture["queries"][0][0]
                # Restore original text bytes and use the same immutable versions for both model runs.
                publish(restored, draft(restored, fixture["documents"][restored], exact=True), 3)
                state = [row for row in call(a, "/api/manuals?env=lab") if row["activeVersion"] is not None]
                shadow_state = call(a, "/api/manuals?env=shadow")
                expected = {row["id"]: row["activeVersion"] for row in state}
                assert expected.keys() == fixture["documents"].keys()
                comparison = dict(baseline=compare(fixture, holdout, expected))
                remove(app_a)
                remove(app_b)
                app(a, args.qwen_digest, "qwen3-embedding:0.6b", 1024)
                app(b, args.qwen_digest, "qwen3-embedding:0.6b", 1024)
                search(b, fixture["queries"][0][1], "vector", status=409)
                for env, records in (("lab", state), ("shadow", shadow_state)):
                    for row in records:
                        publish(row["id"], row["activeVersion"], row["generation"], env=env)
                assert [row for row in call(a, "/api/manuals?env=lab") if row["activeVersion"] is not None] == state
                assert call(a, "/api/manuals?env=shadow") == shadow_state
                comparison.update(qwen=compare(fixture, holdout, expected), qwenDigest=args.qwen_digest,
                                  minimumCosine=0.35, checkedCitationAndEnvironmentIsolation=True)
    finally:
        # Track only resources successfully created by this run. Never touch existing deployments.
        errors = []
        for name in list(reversed(containers)):
            try:
                remove(name)
            except subprocess.SubprocessError:
                errors.append(name)
        if network:
            try:
                command("docker", "network", "rm", release)
            except subprocess.SubprocessError:
                errors.append(release)
        if errors:
            raise RuntimeError(f"Could not remove test resources: {errors}")
    digest = hashlib.sha256()
    with jar.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(block)
    result = dict(status="PASS", cases=cases, candidateSha256=digest.hexdigest(),
                  cleanupVerified=True)
    if args.dashscope:
        result.update(provider="dashscope", model="text-embedding-v4", dimension=1024)
    else:
        result["modelSha256"] = model_sha
    if evaluation is not None:
        result["chineseEvaluation"] = evaluation
    if comparison is not None:
        result["modelComparison"] = comparison
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()
