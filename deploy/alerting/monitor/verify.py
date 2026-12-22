"""Read-only post-deployment checks, run on the Argus host."""
import json
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

from setup import run


def get(url, headers=None):
    with urllib.request.urlopen(urllib.request.Request(url, headers=headers or {}), timeout=5) as response:
        return response.read()


def prom(path):
    return json.loads(get('http://127.0.0.1:9090/api/v1/' + path))['data']


def query(expr):
    rows = prom('query?' + urllib.parse.urlencode({'query': expr}))['result']
    values = {r['metric']['job']: float(r['value'][1]) for r in rows}
    assert len(values) == len(rows)
    return values


def verify():
    deps = {'redis', 'mysql', 'rabbitmq'}
    assert query('up') == dict.fromkeys(deps | {'argus-worker', 'seckill'}, 1)
    for field in ('healthy', 'collected'):
        assert query('argus_dependency_' + field) == dict.fromkeys(deps, 1)
    for metric, jobs, limit in [('argus_dependency_sample_timestamp_seconds', deps, 90),
                                ('argus_alert_queue_sample_timestamp_seconds', {'argus-worker'}, 60)]:
        ages = query('time()-' + metric)
        changes = query('changes(' + metric + '[3m])')
        print(metric, 'ages', ages, 'updates', changes)
        assert set(ages) == set(changes) == jobs
        assert all(-5 <= age <= limit for age in ages.values()) and min(changes.values()) >= 2
    for job, field in [('mysql','questions'), ('redis','connected_clients'), ('rabbitmq','queues')]:
        values = query('argus_dependency_' + field)
        assert set(values) == {job} and values[job] >= 0
        print(field, values[job])
    rules = [r for g in prom('rules')['groups'] for r in g['rules']]
    assert len(rules) == 13 and all(r['health'] == 'ok' for r in rules)
    print('rules', len(rules), 'active alerts', len(prom('alerts')['alerts']))
    for receiver, labels in [('worker-local',['component=argus-worker','alertname=ArgusWorkerQueueStale']),
                             ('argus',['job=redis','alertname=DependencyUnhealthy'])]:
        print(run('docker','exec','argus-alertmanager-1','amtool','config','routes','test',
                  '--config.file=/etc/alertmanager/alertmanager.yml','--verify.receivers='+receiver,*labels))
    headers = {'X-API-Key': Path('monitor/app-key').read_text()}
    assert json.loads(get('http://127.0.0.1:9900/actuator/health', headers))['status'] == 'UP'
    ip = run('docker','inspect','-f','{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}','argus-loki-1')
    for attempt in range(6):
        try:
            assert get('http://' + ip + ':3100/ready').strip() == b'ready'
            break
        except urllib.error.HTTPError as error:
            if error.code != 503 or attempt == 5:
                raise
            time.sleep(4)
    print('App UP, Loki ready,', run('sha256sum','app.jar'))
    print('resident events',run('docker','exec','argus-db-1','psql','-U','argus','-Atc',
                                'select count(*) from alert_events'))


if __name__ == '__main__':
    verify()
