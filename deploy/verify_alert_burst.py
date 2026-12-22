"""Run on the Docker host with candidate.jar and an existing disposable Ollama container."""
import collections
import json
import os
from pathlib import Path
import sys
import time
import urllib.request
import uuid

if '--stub' in sys.argv:
    from http.server import ThreadingHTTPServer, BaseHTTPRequestHandler
    counts = collections.Counter()

    class Fixture(BaseHTTPRequestHandler):
        def reply(self, data, code=200):
            raw = json.dumps(data).encode()
            self.send_response(code)
            self.send_header('Content-Length', str(len(raw)))
            self.end_headers()
            self.wfile.write(raw)

        def do_GET(self):
            if self.path == '/stats':
                return self.reply(counts)
            counts['metrics' if self.path.startswith('/api/v1/') else 'logs'] += 1
            self.reply(dict(status='success', data=dict(resultType='matrix', result=[])))

        def do_POST(self):
            data = self.rfile.read(int(self.headers['Content-Length']))
            mode = Path('/mode').read_text().strip()
            counts[self.path] += 1
            if mode == 'agent':
                if self.path == '/primary' and counts['/primary'] == 1:
                    return self.reply(dict(choices=[dict(message=dict(content='PENDING'))]))
                if self.path == '/local':
                    payload = json.loads(data)
                    assert 'tools' not in payload and 'seckill-01' not in str(payload)
                    assert '工具执行记录数' in str(payload)
                    mode = 'local'
            if self.path == '/primary':
                return self.reply({}, 401)
            if self.path == '/backup' and mode == 'backup':
                time.sleep(2)
                text = '# 告警分析报告\n## 活跃告警清单\n演练\n## 告警根因分析\n未知\n## 结论\n待核实'
                return self.reply(dict(choices=[dict(message=dict(content=text))]))
            if self.path == '/local' and mode == 'local':
                assert 'Authorization' not in self.headers
                req = urllib.request.Request('http://'+os.environ['LOCAL']+':11434/api/chat',
                                             data, {'Content-Type':'application/json'})
                with urllib.request.urlopen(req, timeout=60) as res:
                    return self.reply(json.load(res))
            self.reply({}, 503)

    ThreadingHTTPServer(('127.0.0.1', 18301), Fixture).serve_forever()

from pg16_boot_fixture import PostgresFixture, docker
fixture = PostgresFixture()
fixture.setup('argus_burst_a', 'argus_burst_b')
db = fixture.worker_db
ollama = sys.argv[1]
docker('network','connect',fixture.network,ollama)
import atexit
atexit.register(docker,'network','disconnect',fixture.network,ollama)
ip = json.loads(docker('inspect',ollama))[0]['NetworkSettings']['Networks'][fixture.network]['IPAddress']
mode = Path('mode').resolve()
mode.write_text('backup')
stub = docker('run','--pull=never','-d','--network','container:'+fixture.db,
              '-v',str(Path(__file__).resolve())+':/fixture.py:ro','-v',str(mode)+':/mode:ro',
              '-e','LOCAL='+ip,'python:3.12-alpine','python','/fixture.py','--stub').decode().strip()
atexit.register(docker,'rm','-fv',stub)
key, token = uuid.uuid4().hex, uuid.uuid4().hex
endpoint = 'http://127.0.0.1:18301'
settings = dict(DASHSCOPE_API_KEY='synthetic-only', APP_API_KEY=key, ALERT_WEBHOOK_TOKEN=token,
                ALERTING_ENABLED='true', FEISHU_ENABLED='false', SESSION_STORE='memory',
                ALERT_DATABASE_URL='jdbc:postgresql://127.0.0.1:5432/'+db,
                MANAGEMENT_HEALTH_REDIS_ENABLED='false', SPRING_AI_MCP_CLIENT_ENABLED='false',
                SPRING_MAIN_LAZY_INITIALIZATION='true', ALERT_ANALYSIS_CORRELATION='true',
                ALERT_ANALYSIS_MAX_ATTEMPTS='2', ALERT_ANALYSIS_COLLECT_SECONDS='2',
                ARGUS_LOGGING_PROVIDER='loki', ARGUS_LOGGING_LOKI_BASE_URL=endpoint,
                PROMETHEUS_BASE_URL=endpoint, SPRING_APPLICATION_JSON=json.dumps({'alerting':{'analysis':{
                    'poll-interval-ms':250,'metrics-ms':200,'retry-seconds':32,'investigate':True,
                    'failover':True,'primary-url':endpoint+'/primary','backup-url':endpoint+'/backup',
                    'backup-model':'fixture','ollama-url':endpoint+'/local'}}}))
http = urllib.request.build_opener(urllib.request.ProxyHandler({}))

def request(path, data=None):
    req = urllib.request.Request(base+path, None if data is None else json.dumps(data).encode(),
                                 {'X-API-Key':key,'Authorization':'Bearer '+token,'Content-Type':'application/json'})
    with http.open(req, timeout=8) as r:
        return r.read().decode()

def wait(check, seconds=80):
    until = time.time()+seconds
    while time.time() < until:
        try:
            if check():
                return
        except OSError:
            pass
        time.sleep(.4)
    raise AssertionError(fixture.sql(db,'select alert_name,analysis_status,analysis_error from alert_events'))

def stats():
    return json.loads(docker('exec',stub,'python','-c',
        'import urllib.request;print(urllib.request.urlopen("'+endpoint+'/stats").read().decode())'))

def send(names, state='firing'):
    rows = [dict(status=state, startsAt='2026-12-22T08:00:00Z', fingerprint=n,
                 labels=dict(service='shop', environment='lab', job='seckill', instance='seckill-01',
                             drill='true', alertname=n, symptom='cache' if n in related else n))
            for n in names]
    return json.loads(request('/api/alerts',dict(status=state,alerts=rows)))['data']

def event(id):
    return json.loads(request('/api/alerts/'+id))['data']

def gauge(name):
    return next(float(line.split()[-1]) for line in request('/actuator/prometheus').splitlines()
                if line.startswith('argus_alert_queue_'+name+' '))

related = ['Redis','HTTP5xx','Threads','Logs']
if '--agent' in sys.argv:
    mode.write_text('agent')
    options = json.loads(settings['SPRING_APPLICATION_JSON'])
    options['alerting']['analysis'].update({'event-only':False,'investigation-failover':True})
    settings['SPRING_APPLICATION_JSON'] = json.dumps(options)
    settings['ARGUS_LOGGING_PROVIDER'] = 'none'
    with fixture.application(Path('candidate.jar'), db, settings, True) as base:
        wait(lambda: json.loads(request('/actuator/health'))['status']=='UP')
        first = send(['PoolFull'])
        item = first['eventIds'][0]
        wait(lambda: event(item)['analysisStatus'] in ('succeeded','retry','dead'))
        counts = stats()
        print('agent', counts, event(item)['analysisStatus'],flush=True)
        print(fixture.sql(db,"select stage,outcome from alert_trace_steps order by sequence_id"),flush=True)
        assert counts['metrics']==1 and counts['/primary']==2 and counts['/backup']==2 and counts['/local']==1
        assert event(item)['analysisStatus']=='succeeded' and '降级分析' in event(item)['analysisReport']
        assert send(['PoolFull'],'resolved')['eventIds']==[item]
        print('PASS mid-investigation local fallback, single sample and same event recovery',flush=True)
    sys.exit(0)

with fixture.application(Path('candidate.jar'), db, settings, True) as base:
    wait(lambda: json.loads(request('/actuator/health'))['status']=='UP')
    first = send(related+['Other','Third'])
    assert first['newEvents']==6 and send(related)['duplicates']==4
    wait(lambda: gauge('pending')==6)
    wait(lambda: gauge('leaders')==2 and gauge('pending')>0)
    ids = first['eventIds']
    wait(lambda: all(event(i)['analysisStatus']=='succeeded' for i in ids))
    counts = stats()
    print('cohort',ids,counts,flush=True)
    assert counts['/backup']==counts['metrics']==counts['logs']==3
    assert fixture.sql(db,'select count(*) from incident_members where automatic')=='3'
    detail = json.loads(request('/api/incidents/'+ids[0]))['data']
    assert detail['progress']['completed']==4 and detail['version']==3
    assert all(h['action']=='AUTO_GROUP' for h in detail['history'])
    assert sum(1 for e in detail['events'] for s in e['steps']
               if s['stage']=='cohort' and s['outcome']=='shared')==3
    assert send(related,'resolved')['eventIds']==ids[:4]
    assert all(event(i)['status']=='resolved' and event(i)['repeatCount']==3 for i in ids[:4])
    root = detail['incidentId']
    member = next(i for i in ids[:4] if i!=root)
    change = dict(action='SPLIT',actor='fixture',reason='check revision',memberId=member,version=2)
    try:
        request('/api/incidents/'+root+'/changes',change)
        raise AssertionError('stale change accepted')
    except urllib.error.HTTPError as exc:
        assert exc.code==409
    change['version']=3
    assert json.loads(request('/api/incidents/'+root+'/changes',change))['data']['version']==4
    assert json.loads(request('/api/incidents/'+member))['data']['incidentId']==member
    mode.write_text('local')
    local = send(['Local'])['eventIds'][0]
    wait(lambda: event(local)['analysisStatus']=='succeeded')
    assert '降级分析，根因待确认' in event(local)['analysisReport']
    print('ollama',local,stats(),flush=True)
    mode.write_text('down')
    recover, exhausted = send(['Recover','Exhausted'])['eventIds']
    wait(lambda: gauge('retry')==2 and gauge('oldest_seconds')>0)
    # Keep one task unavailable for both attempts, then let the other retry after cooldown.
    fixture.sql(db,"update alert_events set next_attempt_at=now()+interval '66 seconds' where alert_name='Recover'")
    wait(lambda: gauge('dead')==1)
    assert event(exhausted)['analysisAttempts']==2 and event(exhausted)['analysisError']
    mode.write_text('backup')
    wait(lambda: event(recover)['analysisStatus']=='succeeded')
    assert event(recover)['analysisAttempts']==2
    wait(lambda: gauge('running')==gauge('pending')==gauge('retry')==0)
    assert fixture.sql(db,"select count(*) from alert_trace_steps where stage='persist' and outcome='saved' and event_id='"+recover+"'")=='1'
    print('PASS',fixture.results,recover,exhausted,stats(),flush=True)
