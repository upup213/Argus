"""Run beside the candidate JAR on the isolated Docker host. No model or notifications."""
import datetime
import json
from pathlib import Path
import sys
import time
import urllib.error
import urllib.request
import uuid
from pg16_boot_fixture import PostgresFixture

fixture = PostgresFixture()
fixture.setup('dep_fresh', 'dep_upgrade')
db = fixture.worker_db
key, token, reader = [uuid.uuid4().hex for _ in range(3)]
scope = 'verified-51' if '--live-assets' in sys.argv else 'lab'
settings = dict(DASHSCOPE_API_KEY='synthetic-only', APP_API_KEY=key, ALERT_WEBHOOK_TOKEN=token,
                ALERTING_ENABLED='true', FEISHU_ENABLED='false', SESSION_STORE='memory',
                ALERT_DATABASE_URL='jdbc:postgresql://127.0.0.1:5432/'+db,
                MANAGEMENT_HEALTH_REDIS_ENABLED='false', SPRING_AI_MCP_CLIENT_ENABLED='false',
                SPRING_MAIN_LAZY_INITIALIZATION='true', SPRING_APPLICATION_JSON=json.dumps({
                    'argus': {'assets': {'users': {'fixture': dict(token=reader, environments=[scope], writer=True)}}}}))
http = urllib.request.build_opener(urllib.request.ProxyHandler({}))


def call(path, payload=None, verb='GET'):
    req = urllib.request.Request(base+path, None if payload is None else json.dumps(payload).encode(),
                                 {'X-API-Key': key, 'Authorization': 'Bearer '+token,
                                  'X-Asset-User': 'fixture', 'X-Asset-Token': reader,
                                  'Content-Type': 'application/json'}, method=verb)
    with http.open(req, timeout=10) as response:
        return json.load(response)


def save(kind, name, **kwargs):
    return call('/api/assets?env=lab&expected=0', dict(kind=kind, id=name, name=name, active=True, **kwargs), 'PUT')


def alarm(service):
    start = datetime.datetime.now(datetime.timezone.utc).isoformat().replace('+00:00', 'Z')
    event = dict(status='firing', startsAt=start, fingerprint=service,
                 labels=dict(environment='lab', service=service, job=service, instance=service+'-01',
                             alertname=service+'Down', drill='true'))
    return call('/api/alerts', dict(status='firing', alerts=[event]), 'POST')['data']['eventIds'][0]


with fixture.application(Path('candidate.jar'), db, settings, False) as base:
    for _ in range(75):
        try:
            if call('/actuator/health')['status'] == 'UP':
                break
        except OSError:
            pass
        time.sleep(1)
    else:
        raise AssertionError('startup')
    if '--live-assets' in sys.argv:
        from replay import verify
        verify(call, fixture, db)
        sys.exit(0)
    save('HOST', 'host')
    source, targets = ('seckill', ['redis','rabbitmq','mysql']) if '--seckill' in sys.argv else ('cart',['cache'])
    services = [source, *targets, 'other']
    for svc in services:
        save('SERVICE', svc)
        save('DEPLOYMENT', svc+'01', service=svc, host='host', prometheus=dict(job=svc, instance=svc+'-01'))
    for target in targets:
        save('DEPENDENCY', 'calls-'+target, service=source, targetService=target)
    events = {svc: alarm(svc) for svc in services}
    for svc, anchor in events.items():
        expected = targets if svc==source else [source] if svc in targets else []
        path = '/api/incidents/'+anchor+'/dependencies?environment='
        data = call(path+'lab')['data']
        assert sorted(row['eventId'] for row in data) == sorted(events[name] for name in expected)
        for row in data:
            target = next(t for t in targets if events[t]==row['eventId']) if svc==source else svc
            assert row['sourceDeployment'] == source+'01' and row['targetDeployment'] == target+'01'
        print('synthetic',svc,'related',expected)
        try:
            assert call(path+'other')['code'] == 403
        except urllib.error.HTTPError as error:
            assert error.code == 403
    assert fixture.sql(db,'select count(*) from incident_members') == '0'
    print('PASS HTTP assets, webhook, bidirectional suggestions, unrelated excluded, access denied, zero merges')
