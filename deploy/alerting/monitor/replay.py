"""Only GET from resident services. All writes use the isolated fixture client."""
import datetime as dt
import json
import urllib.error
import urllib.request

from assets import rows

ENV = 'verified-51'
JOBS = ['seckill', 'redis', 'mysql', 'rabbitmq']


def prom(path):
    with urllib.request.urlopen('http://127.0.0.1:9090/api/v1/' + path, timeout=5) as response:
        return json.load(response)['data']


def verify(call, fixture, db):
    rules = [r for g in prom('rules')['groups'] for r in g['rules']]
    assert len(rules) == 13 and all(r['health'] == 'ok' for r in rules)
    labels = {}
    ids = ['host-service']
    for job in JOBS:
        target, = [t for t in prom('targets')['activeTargets'] if t['labels']['job'] == job]
        assert target['health'] == 'up'
        rule, = [r for r in rules if r['name'] == ('SeckillRedisSlow' if job == 'seckill' else 'DependencyUnhealthy')]
        labels[job] = dict(target['labels'], **rule['labels'], alertname=rule['name'], drill='true')
        assert labels[job]['environment'] == ENV
        deployment, = [v['asset'] for v in rows.values() if v['asset']['active']
                       and v['asset']['kind'] == 'DEPLOYMENT' and v['asset'].get('prometheus')
                       and all(v['asset']['prometheus'][k] == labels[job][k] for k in ('job','instance'))]
        assert deployment['service'] == labels[job]['service'] and deployment['host'] == 'host-service'
        ids.extend([deployment['service'], deployment['id']])
    ids.extend('seckill-to-' + job for job in JOBS[1:])
    for key in ids:
        asset = rows[key]['asset']
        assert asset['active']
        body = {k: asset[k] for k in ('kind','id','name','active','host','service','targetService')
                if asset.get(k) is not None}
        if asset['kind'] == 'DEPLOYMENT':
            body['prometheus'] = {k: asset['prometheus'][k] for k in ('job','instance')}
        call('/api/assets?env=' + ENV + '&expected=0', body, 'PUT')

    start = dt.datetime.now(dt.timezone.utc)

    def send(job, status='firing', offset=0):
        event = dict(status=status, labels=labels[job], fingerprint=job + str(offset),
                     startsAt=(start + dt.timedelta(seconds=offset)).isoformat())
        if status == 'resolved':
            event['endsAt'] = (start + dt.timedelta(seconds=5)).isoformat()
        return call('/api/alerts', dict(status=status, alerts=[event]), 'POST')['data']['eventIds'][0]

    events = {job: send(job) for job in JOBS}
    assert len(set(events.values())) == 4 and send('redis') == events['redis']
    for job, anchor in events.items():
        path = '/api/incidents/' + anchor + '/dependencies?environment='
        related = call(path + ENV)['data']
        expected = JOBS[1:] if job == 'seckill' else ['seckill']
        assert sorted(r['eventId'] for r in related) == sorted(events[j] for j in expected)
        for row in related:
            target = next(j for j in JOBS if events[j] == row['eventId']) if job == 'seckill' else job
            assert row['dependencyId'] == 'seckill-to-' + target
            assert row['sourceDeployment'] == 'deployment-seckill-01'
            assert row['targetDeployment'] == 'deployment-' + target + '-01'
        try:
            assert call(path + 'other')['code'] == 403
        except urllib.error.HTTPError as error:
            assert error.code == 403
        print(job, 'related', expected)
    for index, job in enumerate(JOBS):
        assert send(job, 'resolved') == events[job]
        assert fixture.sql(db, "select count(*) from alert_events where status='resolved'") == str(index + 1)
    late = send('redis', offset=91)
    assert not call('/api/incidents/' + late + '/dependencies?environment=' + ENV)['data']
    assert fixture.sql(db, 'select count(*) from incident_members') == '0'
    print('PASS real topology and labels, simulated alerts, dedup, ACL, independent recovery, 91s exclusion, zero merges')
