"""Run on the isolated drill host only. Requires the lab1216 containers."""
import datetime, http.server, json, queue, socket, sqlite3, subprocess, threading, time
from pathlib import Path
from urllib.request import urlopen, Request
from urllib.error import HTTPError


def ip(name):
    return subprocess.check_output(["docker", "inspect", "-f",
        "{{.NetworkSettings.Networks.argus_default.IPAddress}}", "lab1216-" + name], text=True).strip()


def post(url, data, headers=None):
    req = Request(url, json.dumps(data).encode(), {"Content-Type": "application/json", **(headers or {})})
    return urlopen(req, timeout=5).read()


redis, loki, app = ip("redis"), ip("loki"), ip("app")
pool = queue.Queue(1)
pool.put(sqlite3.connect(":memory:", check_same_thread=False))
errors = pending = 0
traces = ["lab1216a01", "lab1216b02", "lab1216c03"]


class Handler(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        global errors, pending
        if self.path == "/metrics":
            self.send_response(200)
            self.send_header("Content-Type", "text/plain; version=0.0.4")
            self.end_headers()
            self.wfile.write((f'hikaricp_connections_pending {pending}\n'
                f'http_server_requests_seconds_count{{status="500"}} {errors}\n').encode())
            return
        if self.client_address[0] != "127.0.0.1" or self.path not in ("/0", "/1", "/2"):
            return self.send_error(404)
        n = int(self.path[1])
        try:
            if n == 0:
                pending += 1
                try:
                    pool.get(timeout=17)
                except queue.Empty:
                    raise TimeoutError("SQL connection acquisition timed out, total=1 active=1 idle=0")
                finally:
                    pending -= 1
            elif n == 1:
                with socket.create_connection((redis, 6379), timeout=0.25) as sock:
                    sock.sendall(b"BLPOP lab-empty 2\r\n")
                    try:
                        sock.recv(256)
                    except socket.timeout:
                        raise TimeoutError("Redis BLPOP read deadline exceeded after 250ms")
            else:
                int("invalid-quantity")
        except (ValueError, TimeoutError) as exc:
            errors += 1
            line = f"ERROR [{traces[n]}] GET /order {type(exc).__name__} {exc}"
            post(f"http://{loki}:3100/loki/api/v1/push", {"streams": [{"stream":
                {"job": "seckill", "service_name": "seckill-app", "instance": "seckill-01"},
                "values": [[str(time.time_ns()), line]]}]})
            return self.send_error(500)
        self.send_error(409)


def serve(host, port):
    server = http.server.ThreadingHTTPServer((host, port), Handler)
    threading.Thread(target=server.serve_forever, daemon=True).start()


serve("172.18.0.1", 19166)
serve("127.0.0.1", 19167)
time.sleep(8)
for n, trace in enumerate(traces):
    if n == 0:
        held = pool.get()
    for _ in range(1 if not n else 4):
        try:
            urlopen(f"http://127.0.0.1:19167/{n}", timeout=25)
        except HTTPError as exc:
            if exc.code != 500:
                raise
        else:
            raise RuntimeError("fault did not trigger")
    if n == 0:
        pool.put(held)
    time.sleep(4)
    alert = {"status": "firing", "startsAt": datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
             "labels": {"alertname": "PoolPendingHigh" if not n else "Http5xxRateHigh",
                        "job": "seckill", "instance": "seckill-01", "severity": "warning", "drill": "true"},
             "annotations": {"businessTraceId": trace, "summary": "connection pool pending > 0" if not n else "HTTP 5xx requests per second > 0"}}
    print(post(f"http://{app}:9900/api/alerts", {"alerts": [alert]},
               {"Authorization": "Bearer " + Path("token").read_text().strip()}), flush=True)
    time.sleep(18)
