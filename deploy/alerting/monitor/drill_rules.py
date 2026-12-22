"""Temporary rules for a supervised Redis latency drill on the two-host lab."""
import hashlib
import json
from pathlib import Path
import sys
import time
import uuid
import yaml

from setup import run, mon, reload_config
from verify import prom, query

path = Path('rules.yml')
group = 'redis-controlled-drill'
jobs = ('redis', 'seckill')
expressions = [
    'min_over_time(argus_dependency_collected{job="redis"}[45s]) == 0',
    'sum by(job,instance)(increase(lettuce_command_completion_seconds_sum{job="seckill",command="INFO"}[50s])) > 1'
]


def wait_group(present):
    for _ in range(20):
        groups = prom('rules')['groups']
        rules = [r for g in groups if g['name'] == group for r in g['rules']]
        if len(rules) == (2 if present else 0) and all(r['health'] == 'ok' for r in rules):
            return
        time.sleep(1)
    raise RuntimeError('rule reload')


def restore(folder):
    original = (folder/'before').read_bytes()
    if path.read_bytes() != original:
        if path.read_bytes() != (folder/'during').read_bytes():
            raise RuntimeError('Concurrent edits, check rules.yml')
        path.write_bytes(original)
    reload_config('prometheus')
    wait_group(False)
    print('restored', hashlib.sha256(path.read_bytes()).hexdigest())


def install():
    if not __debug__:
        raise RuntimeError('Assertions required')
    original = path.read_bytes()
    assert original == (mon/'rules.yml').read_bytes()
    assert not prom('alerts')['alerts'] and all(not query(q) for q in expressions)
    assert query('argus_dependency_collected{job="redis"}') == {'redis':1}
    assert query('up{job="seckill"}') == {'seckill':1}
    assert query('sum by(job)(increase(http_server_requests_seconds_count{job="seckill",uri=~"/api/.*"}[3m]))').get('seckill',0) == 0
    env = json.loads(run('docker','inspect','-f','{{json .Config.Env}}','argus-app-1'))
    assert 'FEISHU_ENABLED=false' in env
    run_id = 'redis-' + uuid.uuid4().hex[:10]
    folder = mon/run_id
    folder.mkdir(mode=0o700)
    (folder/'before').write_bytes(original)
    config = yaml.safe_load(original)
    rules = []
    for name,job,expr in zip(('DrillRedisSampleTimeout','DrillSeckillRedisInfoLatency'),jobs,expressions):
        labels = dict(drill='true', drill_id=run_id, service='svc-real-'+job,
                      environment='verified-51', severity='warning')
        rules.append(dict(alert=name, expr=expr, labels=labels,
                          annotations=dict(summary='Controlled Redis latency drill: '+name)))
    config['groups'].append(dict(name=group, rules=rules))
    candidate = yaml.safe_dump(config, sort_keys=False, allow_unicode=True).encode()
    (folder/'during').write_bytes(candidate)
    (folder/'during').chmod(0o644)
    image = run('docker','inspect','-f','{{.Image}}','argus-prometheus-1')
    run('docker','run','--rm','--network','none','-v',str(folder/'during')+':/rules.yml:ro',
        '--entrypoint','/bin/promtool',image,'check','rules','/rules.yml')
    print(run_id, hashlib.sha256(original).hexdigest(), flush=True)
    run('systemd-run','--unit='+run_id,'--on-active=5min','--timer-property=AccuracySec=1s',
        '/usr/bin/python3','-B',str(mon/'drill_rules.py'),'restore',run_id)
    assert run('systemctl','is-active',run_id+'.timer') == 'active'
    try:
        path.write_bytes(candidate)
        reload_config('prometheus')
        wait_group(True)
        assert not prom('alerts')['alerts']
        print('armed')
    except Exception:
        restore(folder)
        raise


if __name__ == '__main__':
    if sys.argv[1:] == ['install']:
        install()
    elif sys.argv[1] == 'restore' and Path(sys.argv[2]).name == sys.argv[2] and sys.argv[2].startswith('redis-'):
        restore(mon/sys.argv[2])
