"""Start a loopback-only Argus browser fixture with a fresh database."""
import os
from pathlib import Path
import subprocess
import sys
import json
import tempfile
import time
import urllib.request
import uuid

repo = Path.cwd()
work, java, jdbc, chrome, *mode = sys.argv[1:]
manuals = mode == ["manuals"]
if mode and not manuals:
    raise SystemExit("Expected optional mode 'manuals'")
work = Path(work).resolve()
db = "browser_uat_" + uuid.uuid4().hex
key, token, reader = (uuid.uuid4().hex for _ in range(3))
with tempfile.TemporaryDirectory(prefix="argus-browser-") as cwd:
    source = Path(cwd)/"BrowserDb.java"
    source.write_text("""class BrowserDb {
        public static void main(String[] args) throws Exception {
            try (var conn = java.sql.DriverManager.getConnection(
                 "jdbc:postgresql://127.0.0.1:55493/postgres", "argustest", "")) {
                conn.createStatement().execute("CREATE DATABASE " + args[0]);
            }
        }
    }""", encoding="utf-8")
    subprocess.run([java, "-cp", jdbc, str(source), db], check=True)
    env = {k: os.environ[k] for k in ("PATH", "SystemRoot", "TEMP", "TMP", "USERPROFILE") if k in os.environ}
    env.update(APP_API_KEY=key, DASHSCOPE_API_KEY="isolated-no-provider-call",
               BROWSER_UAT_KEY=key, BROWSER_UAT_TOKEN=token, BROWSER_UAT_READER=reader,
               ALERTING_ENABLED="true", ALERT_ANALYSIS_ENABLED="false", FEISHU_ENABLED="false",
               ALERT_DATABASE_URL=f"jdbc:postgresql://127.0.0.1:55493/{db}",
               ALERT_DATABASE_USERNAME="argustest", ALERT_DATABASE_PASSWORD="local-fixture",
               SESSION_STORE="memory", MANAGEMENT_HEALTH_REDIS_ENABLED="false",
               SPRING_AI_MCP_CLIENT_ENABLED="false", SPRING_MAIN_LAZY_INITIALIZATION="true",
               ARGUS_OBSERVABILITY_REQUEST_EVIDENCE="true", LOGGING_LEVEL_ORG_EXAMPLE_COMMON="INFO",
               LOGGING_PATTERN_LEVEL="%5p")
    env["SPRING_APPLICATION_JSON"] = json.dumps({"argus":{"assets":{"users":{
        name:{"token":secret,"writer":name=="writer","environments":["browser-uat"]}
        for name,secret in (("writer",token),("reader",reader))}}}})
    cp = os.pathsep.join([str(repo/"target/classes"), (work/"browser-cp.txt").read_text().strip()])
    prefix = "manual-browser" if manuals else "browser"
    with (work/(prefix+"-app.log")).open("wb") as log:
        app = subprocess.Popen([java,"-cp",cp,"org.example.Main","--server.address=127.0.0.1",
                                "--server.port=19963","--spring.config.location=classpath:/application.yml"],
                               stdout=log, stderr=subprocess.STDOUT, cwd=cwd, env=env)
        try:
            for i in range(100):
                if app.poll() is not None:
                    raise RuntimeError("Fixture application exited")
                try:
                    with urllib.request.urlopen("http://127.0.0.1:19963/actuator/health",timeout=2) as r:
                        if json.load(r).get("status") == "UP": break
                except OSError:
                    pass
                time.sleep(.5)
            else:
                raise RuntimeError("Fixture health failed")
            check = "deploy/verify_manual_admin_browser.cjs" if manuals else "deploy/verify_error_admin_browser.cjs"
            result = subprocess.check_output(["node", check, "19963", chrome, str(work/"source-export.json")],
                                             env=env, timeout=90)
            (work/(prefix+"-result.json")).write_bytes(result)
            print(result.decode("utf-8"))
            if manuals:
                git_result = subprocess.check_output([sys.executable, "deploy/verify_manual_git_import.py", "19963"],
                                                     env=env, timeout=90)
                (work/"manual-git-result.json").write_bytes(git_result)
                print(git_result.decode("utf-8"))
        finally:
            if app.poll() is None:
                app.terminate()
                app.wait(timeout=15)
