"""Disposable real-provider test. Run on Docker host via a private stdin/stdout controller."""
import atexit
import collections
import datetime
import http.server
import json
from pathlib import Path
import socket
import socketserver
import sys
import threading
import time
import urllib.request
import uuid

client = urllib.request.build_opener(urllib.request.ProxyHandler({}))


class Handler(http.server.BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass

    def reply(self, code, result):
        data = json.dumps(result).encode()
        self.send_response(code)
        self.send_header('Content-Type', 'application/json')
        self.send_header('Content-Length', str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        if self.path.startswith('/api/v1/query_range?'):
            service = 'prometheus'
        elif self.path.startswith('/loki/api/v1/query_range?'):
            service = 'loki'
        else:
            return self.reply(404, {})
        with client.open(urls[service]+self.path, timeout=4) as r:
            data = json.load(r)
        assert data['status'] == 'success'
        counts[service] += 1
        print('read', service, 'series', len(data['data']['result']), flush=True)
        self.reply(200, data)

    def do_POST(self):
        data = json.loads(self.rfile.read(int(self.headers['Content-Length'])))
        route = self.path
        counts[route] += 1
        if route == '/notify':
            assert all(a['labels']['alertname']=='ArgusDeliveryFixture' for a in data['alerts'])
            received.append(data['status'])
            assert all(a['labels']['component'] == 'argus-worker' for a in data['alerts'])
            return self.reply(200, {})
        if route == '/local':
            assert 'Authorization' not in self.headers and 'tools' not in data
            assert '工具执行记录数' in str(data) and 'seckill-01' not in str(data)
            req = urllib.request.Request(urls['local']+'/api/chat', json.dumps(data).encode(),
                                         {'Content-Type':'application/json'})
            with client.open(req, timeout=30) as r:
                return self.reply(200, json.load(r))
        if route == '/primary' and counts[route] > 1:
            return self.reply(401, {})
        if route == '/backup' and counts['prometheus'] and counts['loki'] and counts[route] > 1:
            return self.reply(429, {})
        assert route in ('/primary', '/backup') and counts[route] <= 6
        # Only the synthetic decision instruction and redacted observations reach the controller.
        messages = data['messages']
        assert all(m['role'] in ('system','user') for m in messages) and 'tools' not in data
        import re
        prompt=messages[0]['content']
        choices=re.search(r'候选编号仅限 (\[[a-zA-Z0-9_, ]+\])',prompt)[1]
        seen=re.search(r'已执行过的检查不可重复：(\[[a-zA-Z0-9_, ]*\])',prompt)[1]
        print('TURN '+json.dumps(dict(model=data['model'],choices=choices,seen=seen)),flush=True)
        answer = json.loads(sys.stdin.readline())
        self.reply(200, answer)


if '--relay' in sys.argv:
    class Relay(socketserver.BaseRequestHandler):
        def handle(self):
            with socket.socket(socket.AF_UNIX) as upstream:
                upstream.connect('/bridge/control.sock')
                import select
                while True:
                    for s in select.select([self.request, upstream], [], [], 45)[0]:
                        chunk = s.recv(65536)
                        if not chunk:
                            return
                        (self.request if s == upstream else upstream).sendall(chunk)
    socketserver.ThreadingTCPServer.allow_reuse_address = True
    socketserver.ThreadingTCPServer(('127.0.0.1',18301),Relay).serve_forever()

from pg16_boot_fixture import PostgresFixture, docker

fixture = PostgresFixture()
fixture.setup('joint_a','joint_b')
db = fixture.worker_db
counts = collections.Counter()
received = []
urls = {}
for name, port in [('prometheus',9090),('loki',3100),('local',11434)]:
    container = 'argus-'+name+'-1' if name != 'local' else sys.argv[1]
    info = json.loads(docker('inspect',container))[0]
    ip = next(iter(info['NetworkSettings']['Networks'].values()))['IPAddress']
    urls[name] = 'http://'+ip+':'+str(port)
bridge = Path('bridge').resolve()
bridge.mkdir(exist_ok=True)
sock = bridge/'control.sock'
sock.unlink(missing_ok=True)


class UnixHTTP(socketserver.ThreadingMixIn,socketserver.UnixStreamServer):
    daemon_threads = True


server = UnixHTTP(str(sock),Handler)
threading.Thread(target=server.serve_forever,daemon=True).start()


def sidecar(image,*args, mounts=()):
    volumes = [arg for src,dst in mounts for arg in ['-v',str(Path(src).resolve())+':'+dst+':ro']]
    cid = docker('run','-d','--pull=never','--network','container:'+fixture.db,*volumes,image,*args).decode().strip()
    atexit.register(docker,'rm','-fv',cid)
    return cid


sidecar('python:3.12-alpine','python','/relay.py','--relay',mounts=[(__file__,'/relay.py'),(bridge,'/bridge')])
baseurl = 'http://127.0.0.1:18301'
key,token = uuid.uuid4().hex,uuid.uuid4().hex
settings = dict(DASHSCOPE_API_KEY='fixture', APP_API_KEY=key, ALERT_WEBHOOK_TOKEN=token,
                ALERTING_ENABLED='true', FEISHU_ENABLED='false', SESSION_STORE='memory',
                ALERT_DATABASE_URL='jdbc:postgresql://127.0.0.1:5432/'+db,
                MANAGEMENT_HEALTH_REDIS_ENABLED='false', SPRING_AI_MCP_CLIENT_ENABLED='false',
                SPRING_MAIN_LAZY_INITIALIZATION='true', ARGUS_LOGGING_PROVIDER='loki',
                ARGUS_LOGGING_LOKI_BASE_URL=baseurl,PROMETHEUS_BASE_URL=baseurl,
                SPRING_APPLICATION_JSON=json.dumps({'alerting':{'analysis':{
                    'event-only':False,'poll-interval-ms':300,'metrics-ms':1000,'failover':True,
                    'investigation-failover':True,'primary-url':baseurl+'/primary',
                    'backup-url':baseurl+'/backup','backup-model':'deepseek-flash',
                    'ollama-url':baseurl+'/local'}}}))


def call(url,body=None):
    req = urllib.request.Request(url,None if body is None else json.dumps(body).encode(),
            {'X-API-Key':key,'Authorization':'Bearer '+token,'Content-Type':'application/json'})
    with client.open(req,timeout=8) as response:
        return json.load(response)


def wait(check,seconds=80):
    until = time.time()+seconds
    while time.time()<until:
        try:
            if check():
                return
        except OSError:
            pass
        time.sleep(1)
    raise AssertionError('timeout')


def send(status):
    row = dict(status=status, startsAt=start, fingerprint='joint-availability',
               annotations=dict(metric='UP'),labels=dict(instance='seckill-01',job='seckill',
               alertname='AvailabilityCheck',environment='lab',drill='true'))
    if status=='resolved':
        row['endsAt']=datetime.datetime.now(datetime.timezone.utc).isoformat()
    return call(base+'/api/alerts',dict(status=status,alerts=[row]))['data']['eventIds'][0]


def monitor():
    def image(service):
        return json.loads(docker('inspect','argus-'+service+'-1'))[0]['Image']
    Path('am.yml').write_text("""
route:
  receiver: capture
  group_wait: 1s
  group_interval: 2s
  repeat_interval: 1h
receivers:
  - name: capture
    webhook_configs:
      - url: http://127.0.0.1:18301/notify
        send_resolved: true
""")
    Path('prom.yml').write_text("""
global:
  scrape_interval: 2s
  evaluation_interval: 2s
scrape_configs:
  - job_name: argus-worker
    metrics_path: /actuator/prometheus
    http_headers:
      X-API-Key:
        values: ["""+key+"""]
    static_configs:
      - targets: ['127.0.0.1:19957']
rule_files: [/worker.yml, /probe.yml]
alerting:
  alertmanagers:
    - static_configs:
        - targets: ['127.0.0.1:9093']
""")
    Path('probe.yml').write_text("""
groups:
  - name: delivery
    rules:
      - alert: ArgusDeliveryFixture
        expr: vector(time()) < """+str(int(time.time())+22)+"""
        labels: {component: argus-worker}
""")
    for f in ('am.yml','prom.yml','worker.yml','probe.yml'):
        Path(f).chmod(0o644)
    am=sidecar(image('alertmanager'),'--config.file=/am.yml','--cluster.listen-address=',
            mounts=[('am.yml','/am.yml')])
    pm=sidecar(image('prometheus'),'--rules.alert.resend-delay=5s','--config.file=/prom.yml','--storage.tsdb.path=/prometheus',
            mounts=[(f,'/'+f) for f in ('prom.yml','worker.yml','probe.yml')])

    return am,pm

with fixture.application(Path('candidate.jar'),db,settings,True) as base:
    wait(lambda: call(base+'/actuator/health')['status']=='UP')
    am,pm=monitor()
    print('isolated app UP',flush=True)
    start=sys.argv[2] if len(sys.argv)>2 else (datetime.datetime.now(datetime.timezone.utc)-datetime.timedelta(seconds=10)).isoformat()
    item=send('firing')
    def event():
        return call(base+'/api/alerts/'+item)['data']
    wait(lambda: event()['analysisStatus'] in ('retry','dead','succeeded'))
    trace=fixture.sql(db,"select stage,outcome from alert_trace_steps order by sequence_id")
    print(trace,dict(counts),flush=True)
    assert trace.count('executor|OK') >= 2
    assert event()['analysisStatus']=='succeeded' and '降级分析' in event()['analysisReport']
    assert counts['prometheus'] and counts['loki'] and counts['/local']==1
    assert trace.count('provider|success')>=3 and 'decision|cloud-exhausted' in trace
    assert send('resolved')==item and event()['status']=='resolved'
    assert trace.count('decision|model')==2 and 'decision|invalid-fallback' not in trace
    print('PASS joint investigation and recovery',flush=True)
    prom='http://'+fixture.ip+':9090/api/v1/'
    wait(lambda: any(t['health']=='up' for t in call(prom+'targets')['data']['activeTargets']),35)
    rules=[r for g in call(prom+'rules')['data']['groups'] if g['name']=='argus-worker' for r in g['rules']]
    assert len(rules)==3 and all(r['health']=='ok' for r in rules)
    samples=call(prom+'query?query=argus_alert_queue_sample_timestamp_seconds')['data']['result']
    assert samples and 0 <= time.time()-float(samples[0]['value'][1])<60
    print('PASS worker scrape and 3 rules',flush=True)
    try:
        wait(lambda:'resolved' in received,50)
    finally:
        print('receiver',received,flush=True)
        print('am targets',len(call(prom+'alertmanagers')['data']['activeAlertmanagers']),flush=True)
        for cid in (am,pm):
            log=docker('logs',cid).decode()
            print('errors', [line[:150] for line in log.splitlines() if 'ERROR' in line][-3:],flush=True)
    assert received[0]=='firing' and fixture.sql(db,'select count(*) from alert_events')=='1'
    print('PASS isolated Alertmanager to local receiver',received,flush=True)
