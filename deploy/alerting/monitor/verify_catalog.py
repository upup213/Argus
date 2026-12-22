"""Explicit test-host drill replay. Uses real samples, creates and resolves marked events."""
import datetime as dt
import json
import sys
import time
import urllib.request
import uuid

from setup import run


def sql(statement):
    return run('docker','exec','argus-db-1','psql','-XAt','-U','argus','-c',statement)


def replay(job, hint, start):
    fingerprint = uuid.uuid4().hex
    labels = dict(environment='verified-51', job=job, service='svc-real-'+job, instance=job+'-01',
                  alertname='CatalogReplay'+hint, drill='true', severity='warning')
    def send(status):
        event = dict(status=status, labels=labels, fingerprint=fingerprint,
                     startsAt=start, annotations={'metric':hint})
        if status == 'resolved':
            event['endsAt'] = dt.datetime.now(dt.timezone.utc).isoformat()
        request = urllib.request.Request('http://127.0.0.1:9900/api/alerts',
                json.dumps(dict(status=status, alerts=[event])).encode(), headers)
        with urllib.request.urlopen(request,timeout=10) as response:
            return str(uuid.UUID(json.load(response)['data']['eventIds'][0]))

    eid = send('firing')
    print(job,eid,flush=True)
    try:
        for _ in range(90):
            state = sql(f"select analysis_status from alert_events where id='{eid}'")
            if state not in ('pending','running'):
                break
            time.sleep(1)
        trace = sql(f"""select stage,outcome,left(detail,180) from alert_trace_steps
                    where event_id='{eid}' and stage in ('tools','decision','executor','analysis','supervisor')
                    order by sequence_id""")
        print(trace,flush=True)
        assert state == 'succeeded' and 'INVALID_SCOPE' not in trace
        assert 'executor|OK|queryMetricRange' in trace
        if job == 'seckill':
            assert 'tools|asset-scope|' in trace
            assert 'queryAssetEvidence logs ' in trace
            if hint == 'REDIS_INFO_WINDOW_SECONDS':
                assert 'decision|model|' in trace and 'check=dep1_COLLECTED' in trace
                assert 'executor|OK|queryAssetEvidence dep1_COLLECTED' in trace
                assert 'dep2_' not in ''.join(l for l in trace.splitlines() if l.startswith('executor'))
                assert 'dep3_' not in ''.join(l for l in trace.splitlines() if l.startswith('executor'))
                assert sql(f"""select analysis_report like '%svc-real-redis/%metric=COLLECTED%last=0.0%'
                    and analysis_report like '%不能证明共同根因%' from alert_events where id='{eid}'""") == 't'
            else:
                assert 'queryAssetEvidence dep' not in trace
        else:
            assert 'tools|catalog|' in trace
            assert sql(f"select analysis_report like '%未配置可用日志绑定%' from alert_events where id='{eid}'") == 't'
        assert sql(f"select analysis_report like '%metric=%' from alert_events where id='{eid}'") == 't'
    finally:
        assert send('resolved') == eid
        assert sql(f"select status from alert_events where id='{eid}'") == 'resolved'
        print('resolved',eid,flush=True)


if __name__ == '__main__':
    if not __debug__ or sys.argv[1:] not in (['--test-host'], ['--test-host','--joint']):
        raise SystemExit('Explicit --test-host required')
    env = dict(v.split('=',1) for v in json.loads(run('docker','inspect','-f','{{json .Config.Env}}','argus-app-1')))
    assert env['FEISHU_ENABLED']=='false'
    headers = {'X-API-Key':env['APP_API_KEY'],'Authorization':'Bearer '+env['ALERT_WEBHOOK_TOKEN'],
               'Content-Type':'application/json'}
    if '--joint' in sys.argv:
        replay('seckill','REDIS_INFO_WINDOW_SECONDS','2026-12-22T10:53:57.785Z')
        replay('seckill','HEAP_BYTES',(dt.datetime.now(dt.timezone.utc)-dt.timedelta(seconds=20)).isoformat())
    replay('redis','COLLECTED','2026-12-22T10:53:57.785Z')
    for job, hint in [('mysql','THREADS_RUNNING'),('rabbitmq','QUEUE_MESSAGES_READY')]:
        replay(job,hint,(dt.datetime.now(dt.timezone.utc)-dt.timedelta(seconds=20)).isoformat())
