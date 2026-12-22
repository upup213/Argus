"""Verify a disposable standalone Argus Compose deployment on its Linux Docker host.

The project must start with argus-uat-, isolate session and vector networks, and publish no host ports.
The verifier creates a synthetic asset, vector document, log line and Alertmanager event.
"""
import argparse
import hashlib
import json
import re
import subprocess
import time
import urllib.error
import urllib.request
import uuid
from datetime import datetime, timedelta, timezone
from pathlib import Path


def verify(project, directory):
    compose = ['docker', 'compose', '-p', project, '-f', 'compose.yaml', '-f', 'standalone.yaml', '-f', 'uat.yaml']

    def run(args):
        result = subprocess.run(args, cwd=directory, capture_output=True, text=True, timeout=180)
        if result.returncode:
            raise RuntimeError(f'Command failed with exit status {result.returncode}')
        return result.stdout.strip()

    settings = dict(line.split('=', 1) for line in (directory / 'app.env').read_text().splitlines() if '=' in line)
    assert settings.get('DASHSCOPE_API_KEY') and settings['FEISHU_ENABLED'] == 'false'
    key = settings['APP_API_KEY']
    actor = json.loads(settings['SPRING_APPLICATION_JSON'])['argus']['assets']['users']['writer']['token']
    container = {}
    address = {}
    images = {}
    for service in ('app', 'db', 'redis', 'milvus-standalone', 'prometheus', 'loki', 'alertmanager'):
        container[service] = run([*compose, 'ps', '-q', service])
        info = json.loads(run(['docker', 'inspect', container[service]]))[0]
        assert info['Config']['Labels']['com.docker.compose.project'] == project
        assert not any(info['NetworkSettings']['Ports'].values())
        assert info['State']['Health']['Status'] == 'healthy'
        for net in info['NetworkSettings']['Networks']:
            assert net.startswith(project + '_')
            internal = run(['docker', 'network', 'inspect', '-f', '{{.Internal}}', net])
            if net.endswith('_session') or net.endswith('_vectors'):
                assert internal == 'true'
            if net.endswith('_default'):
                assert internal == 'false'
        address[service] = next(iter(info['NetworkSettings']['Networks'].values()))['IPAddress']
        images[service] = info['Image']

    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))
    def request(service, port, path, body=None, method='GET', status=200, trace=None, content='application/json'):
        headers = {'Content-Type': content}
        if service == 'app':
            headers.update({'X-API-Key': key, 'X-Asset-User': 'writer', 'X-Asset-Token': actor, 'Authorization': 'Bearer ' + key})
        if trace:
            headers['X-Trace-Id'] = trace
        data = body if isinstance(body, bytes) else (None if body is None else json.dumps(body).encode())
        req = urllib.request.Request(f'http://{address[service]}:{port}{path}', data=data, headers=headers, method=method)
        with opener.open(req, timeout=55) as response:
            assert response.status == status
            if trace:
                assert response.headers['X-Trace-Id'] == trace
            raw = response.read().decode()
            if path == '/api/chat_stream':
                return [json.loads(line[5:]) for line in raw.splitlines() if line.startswith('data:')]
            return json.loads(raw) if raw and (response.headers.get_content_type().endswith('json') or raw.lstrip().startswith(('{','['))) else raw

    def app(path, *args, **kwargs):
        return request('app', 9900, path, *args, **kwargs)

    def redis(*args):
        return run([*compose, 'exec', '-T', 'redis', 'redis-cli', *args])

    def wait(action, seconds=75):
        deadline = time.monotonic() + seconds
        while time.monotonic() < deadline:
            try:
                result = action()
                if result:
                    return result
            except (urllib.error.URLError, TimeoutError):
                pass
            time.sleep(0.5)
        raise RuntimeError('Timed out waiting for fixture evidence')

    assert app('/actuator/health')['status'] == 'UP'
    fixture = uuid.uuid4().hex[:12]
    host_name, service_name, deployment_name = 'fixture-host-' + fixture, 'seckill-' + fixture, 'fixture-app-' + fixture
    for kind, name, body in [('HOST', host_name, {}), ('SERVICE', service_name, {}),
                             ('DEPLOYMENT', deployment_name, {'host': host_name, 'service': service_name,
                                                          'prometheus': {'job': 'seckill', 'instance': 'compose-01'}})]:
        app('/api/assets?env=lab&expected=0', dict(kind=kind,id=name,name=name,active=True,**body), 'PUT')
    prom_id = 'compose-prom-' + uuid.uuid4().hex
    def investigate():
        result = app('/api/ai_ops/investigate', dict(environment='lab',service=service_name,deployment=deployment_name), 'POST', trace=prom_id)
        assert result['status'] == 'OK' and result['samples'] >= 1, result['status']
        return result['samples']
    wait(lambda: request('prometheus', 9090, '/api/v1/query?query=up%7Bjob%3D%22seckill%22%7D')['data']['result'])
    samples = investigate()

    session = 'compose-session-' + uuid.uuid4().hex
    traces = {}
    for path, async_worker in [('/api/chat', False), ('/api/chat_stream', True)]:
        trace = 'compose-web-' + uuid.uuid4().hex
        traces[trace] = (async_worker, dict(model=0, planner=0, executor=0, prometheus=0, loki=0))
        reply = app(path, dict(question=service_name + '部署在哪', id=session), 'POST', trace=trace)
        assert deployment_name in json.dumps(reply, ensure_ascii=False)
    assert redis('EXISTS', 'argus:session:' + session) == '1'
    traces[prom_id] = (False, dict(model=0,planner=0,executor=0,prometheus=1,loki=0))

    text = 'Compose wire test for Redis embedding cache and Milvus vector inserts. ' * 3
    text = text.strip()
    vector = json.dumps([1.0] + [0.0]*1023, separators=(',', ':'))
    cache_key = 'argus:cache:embedding:' + hashlib.sha256(text.encode()).hexdigest()
    assert redis('SET', cache_key, vector, 'EX', '300') == 'OK'
    boundary = 'compose-smoke'
    upload = (f'--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="compose-smoke.md"\r\n'
              f'Content-Type: text/markdown\r\n\r\n{text}\r\n--{boundary}--\r\n').encode()
    task = app('/api/upload', upload, 'POST', content=f'multipart/form-data; boundary={boundary}')['data']['taskId']
    def indexed():
        status = app('/api/index/tasks/' + task)['data']['status']
        assert status != 'FAILED', 'Index task failed'
        return status == 'SUCCESS'
    wait(indexed)
    def query_vector():
        result = request('milvus-standalone', 19530, '/v2/vectordb/entities/query', {'collectionName':'compose_fixture',
                         'filter':'content like "Compose wire test%"','outputFields':['content'],'limit':1}, 'POST')
        return result.get('code') == 0 and any(row.get('content') == text for row in result.get('data', []))
    assert wait(query_vector)

    name = 'ComposeWiring' + uuid.uuid4().hex[:12]
    business = 'compose-log-' + uuid.uuid4().hex[:12]
    message = f'[{business}] TimeoutError: synthetic compose smoke'
    request('loki', 3100, '/loki/api/v1/push', {'streams':[{'stream':{'job':'seckill','service_name':'seckill-app','instance':'compose-01'},
                'values':[[str(time.time_ns()),message]]}]}, 'POST', 204)
    now = datetime.now(timezone.utc)
    labels = {'alertname':name,'job':'seckill','instance':'compose-01','drill':'true'}
    def deliver(end):
        request('alertmanager', 9093, '/api/v2/alerts', [dict(labels=labels, annotations={'businessTraceId':business},
                startsAt=now.isoformat(), endsAt=end.isoformat())], 'POST')
    def sql(q):
        return run([*compose, 'exec', '-T', 'db', 'psql', '-XAt', '-v', 'ON_ERROR_STOP=1', '-U', 'argus', '-d', 'argus', '-c', q])
    deliver(now + timedelta(minutes=3))
    event = wait(lambda: sql(f"select id from alert_events where alert_name='{name}'"), 90)
    assert re.fullmatch(r'[0-9a-f-]{36}', event)
    def log_trace():
        return next((step for step in app('/api/alerts/'+event+'/trace')['data']['steps']
                     if step['stage']=='LOGS' and step['outcome']=='OK' and step['detail']=='rows=1'), None)
    assert wait(log_trace)
    deliver(datetime.now(timezone.utc))
    assert wait(lambda: app('/api/alerts/'+event)['data']['status'] == 'resolved')
    assert sql(f"select count(*) from alert_events where alert_name='{name}'") == '1'

    def logs():
        return run([*compose, 'logs', '--no-color', 'app'])
    def evidence(trace):
        return [line.split('argus_request_evidence ',1)[-1] for line in logs().splitlines()
                if f'argus_request_evidence trace_id={trace} ' in line]
    wait(lambda: evidence('alert-'+event+'-1'))
    result = {}
    for trace, (async_worker, counts) in traces.items():
        lines = evidence(trace)
        assert len(lines) == 1, (trace, len(lines))
        values = dict(x.split('=', 1) for x in lines[0].split())
        assert values['async_worker'] == str(async_worker).lower() and values['http_status'] == '200'
        assert all(values[k] == str(v) for k,v in counts.items()), values
        result[trace] = values
    alert = evidence('alert-'+event+'-1')
    assert len(alert) == 1 and 'loki=1' in alert[0]
    assert 'Embedding cache hit/miss: 1/0' in logs()
    alert_analysis = app('/api/alerts/'+event)['data']['analysisStatus']
    assert alert_analysis == 'succeeded', alert_analysis
    run([*compose, 'up', '-d', '--pull', 'never', '--no-deps', '--force-recreate', '--wait', '--wait-timeout', '110', 'app'])
    info = json.loads(run(['docker', 'inspect', run([*compose, 'ps', '-q', 'app'])]))[0]
    address['app'] = next(iter(info['NetworkSettings']['Networks'].values()))['IPAddress']
    assert redis('EXISTS', 'argus:session:' + session) == '1'
    assert app('/api/alerts/'+event)['data']['status']=='resolved' and query_vector()
    return dict(event=event, alert_analysis=alert_analysis, loki='OK rows=1', recovery='same event',
                milvus='vector written and read', index_task=task, redis='session and embedding cache',
                prometheus_samples=samples, request_evidence=result, alert_evidence=alert[0],
                app_recreated=True, images=images, jar_sha256=hashlib.sha256((directory/'app.jar').read_bytes()).hexdigest())


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('project')
    parser.add_argument('directory', type=Path)
    args = parser.parse_args()
    if not __debug__ or not re.fullmatch(r'argus-uat-[a-z0-9]{8,32}', args.project):
        parser.error('Use assertions and a dedicated argus-uat-* project')
    print(json.dumps(verify(args.project, args.directory.resolve()), indent=2))
