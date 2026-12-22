"""Run in /opt/argus/monitor on the Argus Docker host."""
import datetime
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import urllib.request
import yaml

if not __debug__:
    raise RuntimeError('Run with assertions enabled')

root=Path('/opt/argus')
os.chdir(root)
mon=root/'monitor'
compose=['docker','compose','-p','argus','-f','compose.yaml','-f','monitor/monitor.yaml']
files=['push.conf','rules.yml','prometheus.yml','alertmanager.yml']


def run(*args):
    return subprocess.check_output(args,stderr=subprocess.STDOUT,timeout=60).decode().strip()


def up(name):
    run(*compose,'up','-d','--no-deps','--pull','never',name)


def read(name):
    return yaml.safe_load(Path(name).read_text())


def reload_config(name):
    run('docker','kill','--signal=HUP','argus-'+name+'-1')


def install():
    os.umask(0o077)
    if (mon/'backup').exists():
        previous = Path((mon/'backup').read_text())
        assert (previous/'database.dump').is_file() and all((previous/f).is_file() for f in files)
        assert '/argus/telemetry' in Path('push.conf').read_text()
        assert (mon/'app-key').is_file()
        assert run('docker','inspect','-f','{{.State.Running}}','argus-dependency-bridge-1') == 'true'
        print('Already installed, preserved', previous)
        return
    backup=root/'releases'/datetime.datetime.now().strftime('%Y%m%d-%H%M%S-monitor')
    backup.mkdir()
    for f in files:
        shutil.copy2(f,backup/f)
    print('backup',backup,flush=True)
    run('docker','exec','argus-db-1','pg_dump','-U','argus','-Fc','-f','/tmp/argus-monitor.dump','argus')
    run('docker','cp','argus-db-1:/tmp/argus-monitor.dump',str(backup/'database.dump'))
    run('docker','exec','argus-db-1','rm','/tmp/argus-monitor.dump')
    assert (backup/'database.dump').read_bytes().startswith(b'PGDMP')
    env=json.loads(run('docker','inspect','-f','{{json .Config.Env}}','argus-app-1'))
    values=dict(k.split('=',1) for k in env)
    assert values['FEISHU_ENABLED']=='false' and values['APP_API_KEY']
    (mon/'app-key').write_text(values['APP_API_KEY'])
    os.chown(mon/'app-key',65534,65534)
    (mon/'app-key').chmod(0o400)
    (mon/'state').mkdir(exist_ok=True)
    os.chown(mon/'state',65534,65534)
    for f in ['collect.py','bridge.py']:
        (mon/f).chmod(0o644)
    up('dependency-bridge')
    conf=Path('push.conf')
    original=conf.read_text()
    assert 'ssl_verify_client on;' in original and '  location / {' in original
    if '/argus/telemetry' not in original:
        conf.write_text(original.replace('  location / {','''  location = /argus/telemetry {
    limit_except POST { deny all; }
    client_max_body_size 16k;
    resolver 127.0.0.11 valid=10s;
    set $bridge dependency-bridge;
    proxy_pass http://$bridge:9188;
  }
  location / {'''))
    try:
        run('docker','exec','argus-ingest-1','nginx','-t')
        run('docker','exec','argus-ingest-1','nginx','-s','reload')
    except Exception:
        conf.write_text(original)
        raise
    (mon/'backup').write_text(str(backup))
    print('bridge installed')


def configure():
    backup=Path((mon/'backup').read_text())
    prom=read(backup/'prometheus.yml')
    am=read(backup/'alertmanager.yml')
    rules=read(backup/'rules.yml')
    assert [x['job_name'] for x in prom['scrape_configs']]==['seckill']
    targets=prom['scrape_configs'][0]['static_configs']
    assert len(targets)==1 and targets[0]['labels']['instance']=='seckill-01'
    assert targets[0]['labels'].get('argus_env','verified-51')=='verified-51'
    targets[0]['labels']['argus_env']='verified-51'
    assert not am['route'].get('routes')
    am['route']['routes']=[dict(receiver='worker-local',matchers=['component="argus-worker"'])]
    am['receivers'].append(dict(name='worker-local',webhook_configs=[
        dict(url='http://dependency-bridge:9188/worker',send_resolved=True)]))
    for group in rules['groups']:
        if group['name']=='seckill':
            for rule in group['rules']:
                rule['labels'].update(environment='verified-51',service='svc-real-seckill')
    for extra in ['dependencies.yml','argus-worker.rules.yml']:
        rules['groups'].extend(read(mon/extra)['groups'])
    for job in ['redis','mysql','rabbitmq']:
        labels=dict(instance=job+'-01',service='svc-real-'+job,environment='verified-51')
        prom['scrape_configs'].append(dict(job_name=job,metrics_path='/metrics/'+job,
            static_configs=[dict(targets=['dependency-bridge:9188'],labels=labels)]))
    prom['scrape_configs'].append(dict(job_name='argus-worker',metrics_path='/actuator/prometheus',
        http_headers={'X-API-Key':dict(files=['/etc/prometheus/app-key'])},
        static_configs=[dict(targets=['app:9900'])]))
    desired={'alertmanager.yml':am,'rules.yml':rules,'prometheus.yml':prom}
    if all(read(name)==data for name,data in desired.items()):
        print('Configuration unchanged')
        return
    if any(Path(name).read_bytes()!=(backup/name).read_bytes() for name in desired):
        raise RuntimeError('Unexpected configuration drift. Review before applying.')
    assert not json.load(urllib.request.urlopen('http://127.0.0.1:9090/api/v1/alerts',timeout=5))['data']['alerts']
    for path,data in desired.items():
        (mon/path).write_text(yaml.safe_dump(data,sort_keys=False,allow_unicode=True))
        (mon/path).chmod(0o644)
    for service,tool,path in [('alertmanager','amtool','alertmanager.yml'),('prometheus','promtool','prometheus.yml')]:
        image=run('docker','inspect','-f','{{.Image}}','argus-'+service+'-1')
        mount='/etc/'+service
        args=['docker','run','--rm','--network','none','--entrypoint','/bin/'+tool]
        for name in ([path,'rules.yml','app-key'] if service=='prometheus' else [path]):
            args+=['-v',str(mon/name)+':'+mount+'/'+name+':ro']
        run(*args,image,'check-config' if service=='alertmanager' else 'check',
            *([] if service=='alertmanager' else ['config']),mount+'/'+path)
    try:
        Path('alertmanager.yml').write_bytes((mon/'alertmanager.yml').read_bytes())
        reload_config('alertmanager')
        import time
        time.sleep(2)
        ip=run('docker','inspect','-f','{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}','argus-alertmanager-1')
        status=json.load(urllib.request.urlopen('http://'+ip+':9093/api/v2/status'))
        assert 'worker-local' in status['config']['original']
        for name in ['rules.yml','prometheus.yml']:
            Path(name).write_bytes((mon/name).read_bytes())
        up('prometheus')
        for _ in range(40):
            try:
                data=json.load(urllib.request.urlopen('http://127.0.0.1:9090/api/v1/targets',timeout=3))['data']
                health={t['labels']['job']:t['health'] for t in data['activeTargets']}
                if len(health)==5 and set(health.values())=={'up'}:
                    print('targets',health)
                    return
            except OSError:
                pass
            time.sleep(1)
        raise RuntimeError('target readiness')
    except Exception:
        backup=Path((mon/'backup').read_text())
        for name in ['rules.yml','prometheus.yml','alertmanager.yml']:
            Path(name).write_bytes((backup/name).read_bytes())
        run(*compose[:6],'up','-d','--no-deps','--pull','never','--force-recreate','prometheus')
        reload_config('alertmanager')
        raise


if __name__=='__main__':
    {'install':install,'configure':configure}[sys.argv[1]]()
