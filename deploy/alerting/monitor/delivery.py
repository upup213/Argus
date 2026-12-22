"""Isolated Alertmanager delivery using only the resident worker route. No external network."""
import datetime as dt
import json
from pathlib import Path
import tempfile
import time
import urllib.request
import uuid
import yaml

from setup import run, mon, read

network = 'worker-check-' + uuid.uuid4().hex[:10]
names = {r['alert'] for g in read('rules.yml')['groups'] if g['name'] == 'argus-worker' for r in g['rules']}
am = read('alertmanager.yml')
route, = [r for r in am['route']['routes'] if r['receiver'] == 'worker-local']
receiver, = [r for r in am['receivers'] if r['name'] == 'worker-local']
assert len(names) == 3 and receiver == dict(name='worker-local', webhook_configs=[
    dict(url='http://dependency-bridge:9188/worker', send_resolved=True)])
config = dict(route=dict(receiver='discard', routes=[route], group_wait='1s', group_interval='2s',
                         repeat_interval='1h'), receivers=[dict(name='discard'), receiver])
containers = []


def launch(resident, args, *command):
    image = run('docker','inspect','-f','{{.Image}}','argus-'+resident+'-1')
    cid = run('docker','run','--network',network,'--pull=never','-d',*args,image,*command)
    containers.append(cid)
    return cid


def check(url, bridge):
    http = urllib.request.build_opener(urllib.request.ProxyHandler({}))
    for _ in range(30):
        try:
            with http.open(url+'/-/ready', timeout=2):
                break
        except OSError:
            time.sleep(1)
    else:
        raise RuntimeError('Alertmanager readiness')
    time.sleep(2)
    start = dt.datetime.now(dt.timezone.utc) - dt.timedelta(seconds=10)
    for status in ('firing','resolved'):
        end = dt.datetime.now(dt.timezone.utc) + dt.timedelta(seconds=180 if status=='firing' else -1)
        data = [dict(labels=dict(component='argus-worker', alertname=n, severity='critical'),
                     startsAt=start.isoformat(), endsAt=end.isoformat()) for n in names]
        req = urllib.request.Request(url+'/api/v2/alerts', json.dumps(data).encode(),
                                     {'Content-Type':'application/json'})
        with http.open(req, timeout=5) as response:
            assert response.status == 200
        for _ in range(20):
            logs = run('docker','exec',bridge,'cat','/state/worker.log')
            records = [json.loads(s) for s in logs.splitlines()]
            if {r['alert'] for r in records if r['status']==status} == names:
                print(status, sorted(names))
                break
            time.sleep(1)
        else:
            raise AssertionError(status)


with tempfile.TemporaryDirectory() as tmp:
    path = Path(tmp)/'alertmanager.yml'
    path.write_text(yaml.safe_dump(config))
    path.chmod(0o644)
    run('docker','network','create','--internal',network)
    try:
        bridge = launch('dependency-bridge',['--network-alias','dependency-bridge','--user','65534:65534',
            '--tmpfs','/state:uid=65534,gid=65534','-v',str(mon/'bridge.py')+':/app/bridge.py:ro',
            '-v',str(mon/'collect.py')+':/app/collect.py:ro'], 'python','-B','/app/bridge.py')
        am_id = launch('alertmanager',['-v',str(path)+':/etc/alertmanager/alertmanager.yml:ro'])
        ip = run('docker','inspect','-f','{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}',am_id)
        check('http://'+ip+':9093',bridge)
    finally:
        if containers:
            run('docker','rm','-fv',*containers)
        run('docker','network','rm',network)
