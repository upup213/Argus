"""Check application JARs against disposable loopback databases or an isolated PostgreSQL 16 Docker fixture."""
import argparse
import hashlib
import json
import os
import pathlib
import re
import subprocess
import tempfile
import time
import urllib.error
import urllib.request
import uuid

p = argparse.ArgumentParser(description=__doc__)
p.add_argument("--old", type=pathlib.Path, required=True)
p.add_argument("--new", type=pathlib.Path, required=True)
p.add_argument("--pg-port", type=int)
p.add_argument("--docker-pg16", action="store_true", help="Run with a new disposable PostgreSQL 16 and Java 17 on a Linux Docker host")
p.add_argument("--http-port", type=int, default=19957)
p.add_argument("--fresh-db", default="argus_boot_fresh")
p.add_argument("--upgrade-db", default="argus_boot_upgrade")
p.add_argument("--manual-index", action="store_true",
               help="Also publish and query a managed handover fixture across repeated starts")
p.add_argument("--rollback", action="store_true",
               help="Also rehearse binary rollback before and after a 5.2 dependency write")
a = p.parse_args()
if not __debug__:
    p.error("Assertions must be enabled")
if a.docker_pg16:
    if a.pg_port is not None or not a.rollback:
        p.error("Use --docker-pg16 with --rollback and without --pg-port")
    from pg16_boot_fixture import PostgresFixture
    fixture = PostgresFixture()
    a.pg_port = 5432
elif not a.pg_port:
    p.error("Supply --pg-port for loopback mode")
if a.fresh_db == a.upgrade_db or not all(re.fullmatch(r"argus_boot_[a-z0-9_]{1,50}", name)
                                        for name in (a.fresh_db, a.upgrade_db)):
    p.error("Use two distinct disposable argus_boot_* PostgreSQL database names")
key, token, webhook = [uuid.uuid4().hex for _ in range(3)]
verify = {}
root = f"http://127.0.0.1:{a.http_port}"
run_id = uuid.uuid4().hex

local_http = urllib.request.build_opener(urllib.request.ProxyHandler({}))

def call(path, body=None, method="GET", status=200):
    h = {"X-API-Key": key, "X-Asset-User": "bootcheck", "X-Asset-Token": token,
         "Authorization": "Bearer " + webhook, "Content-Type": "application/json"}
    req = urllib.request.Request(root+path, None if body is None else json.dumps(body).encode(), h, method=method)
    with local_http.open(req, timeout=10) as r:
        assert r.status == status
        return json.load(r)

def start(jar, db, check, worker=False):
    global root
    env = {k: os.environ[k] for k in ("PATH", "SystemRoot", "TEMP", "TMP", "HOME", "USERPROFILE", "JAVA_HOME") if k in os.environ}
    env.update({
        "DASHSCOPE_API_KEY": "isolated-no-provider-call",
        "APP_API_KEY": key, "ALERT_WEBHOOK_TOKEN": webhook,
        "SPRING_APPLICATION_JSON": json.dumps({"argus":{"assets":{"users":{"bootcheck":{
            "token":token,"writer":True,"environments":["bootcheck"]}}}}}),
        "ALERTING_ENABLED": "true", "ALERT_ANALYSIS_ENABLED": "false", "FEISHU_ENABLED": "false",
        "ALERT_DATABASE_URL": f"jdbc:postgresql://127.0.0.1:{a.pg_port}/{db}",
        "ALERT_DATABASE_USERNAME": os.getenv("BOOTCHECK_PG_USER","argustest"),
        "ALERT_DATABASE_PASSWORD": os.getenv("BOOTCHECK_PG_PASSWORD","local-fixture"),
        "SESSION_STORE":"memory", "MANAGEMENT_HEALTH_REDIS_ENABLED":"false",
        "SPRING_AI_MCP_CLIENT_ENABLED":"false", "SPRING_MAIN_LAZY_INITIALIZATION":"true"
    })
    if a.docker_pg16:
        with fixture.application(jar, db, env, worker) as address:
            root = address
            for _ in range(150):
                try:
                    if call("/actuator/health")["status"] == "UP":
                        break
                except OSError:
                    pass
                time.sleep(0.5)
            else:
                raise RuntimeError("Application did not become healthy")
            check()
        return
    with tempfile.TemporaryDirectory(prefix="argus-bootcheck-") as work:
        log = pathlib.Path(work)/"app.log"
        with log.open("wb") as output:
            java = str(pathlib.Path(env["JAVA_HOME"])/"bin"/("java.exe" if os.name=="nt" else "java")) if "JAVA_HOME" in env else "java"
            cmd = [java,"-jar",str(jar.resolve()),f"--server.port={a.http_port}","--server.address=127.0.0.1"]
            proc = subprocess.Popen(cmd,cwd=work,env=env,stdout=output,stderr=subprocess.STDOUT)
            try:
                for _ in range(100):
                    if proc.poll() is not None:
                        break
                    try:
                        healthy = call("/actuator/health")["status"]=="UP"
                    except (OSError, urllib.error.URLError):
                        if proc.poll() is not None:
                            break
                        healthy = False
                    if healthy:
                        check()
                        return
                    time.sleep(0.5)
                raise RuntimeError("Application did not become healthy")
            finally:
                if proc.poll() is None:
                    proc.terminate()
                    try:
                        proc.wait(timeout=12)
                    except subprocess.TimeoutExpired:
                        proc.kill()
                        proc.wait()
                if os.getenv("BOOTCHECK_DIAGNOSTICS") == "1":
                    print(log.read_text(encoding="utf-8",errors="replace").splitlines()[-35:])

def candidates():
    assert call("/api/assets/candidates?env=bootcheck")==[]

def create_legacy():
    # The 5.1 lazy initializer is ordered by the event repository.
    event=call("/api/alerts",{"status":"firing","receiver":"bootcheck","alerts":[{
        "status":"firing","labels":{"alertname":"BootCheck","instance":run_id},
        "startsAt":"2026-01-01T00:00:00Z","annotations":{"summary":"isolated schema upgrade"}
    }]},"POST",202)["data"]["eventIds"][0]
    rev=call("/api/assets?env=bootcheck&expected=0",{"id":"fixture","kind":"HOST","name":"Fixture","active":True},"PUT")
    verify.update(revision=rev,event=event,baseline=call("/api/alerts/"+event)["data"])

def check_upgrade():
    candidates()
    r=call("/api/assets?env=bootcheck")["fixture"]
    assert r["revision"]==verify["revision"] and r["asset"]["name"]=="Fixture"
    assert call("/api/alerts/"+verify["event"])["data"]==verify["baseline"]

def check_fresh():
    candidates()
    assert call("/api/assets?env=bootcheck")=={}

def write_manual():
    check_fresh()
    draft = call("/api/manuals/boot-manual/versions?env=bootcheck",
                 {"title":"Boot check manual","markdown":"bootfixtureword"},
                 "POST")
    verify["manual"] = draft
    call("/api/manuals/boot-manual/active?env=bootcheck&expected=0&version="+str(draft),method="PUT")
    check_manual()

def check_manual():
    hits=call("/api/manuals/search?env=bootcheck&query=bootfixtureword")
    assert len(hits)==1 and hits[0]["id"]=="boot-manual" and hits[0]["version"]==verify["manual"]

def check_legacy():
    r = call("/api/assets?env=bootcheck")["fixture"]
    assert r["revision"] == verify["revision"]
    assert r["asset"]["name"] == "Fixture"
    assert call("/api/alerts/"+verify["event"])["data"] == verify["baseline"]

def write_dependency():
    for service in ("source-service", "target-service"):
        call("/api/assets?env=bootcheck&expected=0",
             {"id":service,"kind":"SERVICE","name":service,"active":True}, "PUT")
    verify["dependency_revision"] = call("/api/assets?env=bootcheck&expected=0",
        {"id":"fixture-edge","kind":"DEPENDENCY","name":"Fixture edge","active":True,
         "service":"source-service","targetService":"target-service"}, "PUT")
    verify["with_dependency"] = call("/api/assets?env=bootcheck")
    assert verify["with_dependency"]["fixture-edge"]["revision"] == verify["dependency_revision"]

def check_unsafe_rollback():
    assert call("/api/alerts/"+verify["event"])["data"] == verify["baseline"]
    try:
        call("/api/assets?env=bootcheck")
    except urllib.error.HTTPError as error:
        assert error.code == 500
        error.close()
    else:
        raise AssertionError("Expected 5.1 asset read to reject 5.2 dependency data")

def check_reupgrade():
    check_upgrade()
    assert call("/api/assets?env=bootcheck") == verify["with_dependency"]

if a.docker_pg16:
    fixture.setup(a.fresh_db, a.upgrade_db)
start(a.new,a.fresh_db,write_manual if a.manual_index else check_fresh)
start(a.new,a.fresh_db,check_manual if a.manual_index else check_fresh)
start(a.old,a.upgrade_db,create_legacy)
if a.docker_pg16:
    fixture.backup(a.upgrade_db)
start(a.new,a.upgrade_db,check_upgrade)
start(a.new,a.upgrade_db,check_upgrade)
rollback = {}
if a.rollback:
    start(a.old,a.upgrade_db,check_legacy)
    start(a.new,a.upgrade_db,write_dependency)
    start(a.old,a.upgrade_db,check_unsafe_rollback)
    start(a.new,a.upgrade_db,check_reupgrade)
    rollback = {"binary_rollback_before_dependency":"PASS",
                "old_asset_http_after_dependency":500,
                "old_alert_read_after_dependency":"PASS",
                "reupgrade_preserves_dependency_and_existing_records":"PASS"}
if a.docker_pg16:
    fixture.restore_current(a.upgrade_db)
    start(a.new,fixture.current,check_reupgrade)
    fixture.restore()
    start(a.old,fixture.restored,check_legacy)
    start(a.new,fixture.restored,check_upgrade)
    rollback.update(fixture.worker_test(start, call, a.new))
    rollback.update(fixture.results)
    fixture.close()
if a.manual_index:
    rollback["manual_index_repeat"]="PASS"
print(json.dumps({"fresh":"PASS","upgrade":"PASS","repeat":"PASS","asset_revision_preserved":True,
                  "event_preserved":True,"old":hashlib.sha256(a.old.read_bytes()).hexdigest(),
                  "new":hashlib.sha256(a.new.read_bytes()).hexdigest(), **rollback}))
