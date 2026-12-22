"""One read-only sample per dependency. No Docker socket inside the receiver."""
import concurrent.futures
import json
import os
import ssl
import subprocess
import time
import urllib.request
from pathlib import Path
from urllib.parse import urlsplit

FIELDS = {
    'redis': ['connected_clients', 'used_memory', 'evicted_keys', 'rejected_connections', 'blocked_clients'],
    'mysql': ['threads_connected', 'threads_running', 'questions', 'slow_queries', 'aborted_connects'],
    'rabbitmq': ['connections', 'queues', 'consumers', 'queue_messages_ready', 'queue_messages_unacked']
}
client = urllib.request.build_opener(urllib.request.ProxyHandler({}))


def run(*args):
    return subprocess.check_output(['docker', *args], timeout=6, stderr=subprocess.DEVNULL).decode()


def sample(job):
    container = 'seckill-'+job
    try:
        state = run('inspect','-f','{{.State.Health.Status}}',container).strip()
        if job == 'redis':
            rows = run('exec',container,'redis-cli','--raw','INFO').splitlines()
            values = dict(line.split(':',1) for line in rows if ':' in line)
        elif job == 'mysql':
            # Reuse the server's local socket inside the container. No passwords in arguments or output.
            rows = run('exec',container,'sh','-ec',
                       'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql --protocol=socket -uroot -NB -e "SHOW GLOBAL STATUS"').splitlines()
            values = dict(line.lower().split('\t',1) for line in rows if '\t' in line)
        else:
            address = run('inspect','-f','{{(index .NetworkSettings.Networks "seckill-lab_default").IPAddress}}',container).strip()
            with client.open('http://'+address+':15692/metrics',timeout=5) as response:
                rows = response.read(4194304).decode().splitlines()
            values = {line.split()[0][9:]:line.split()[1] for line in rows if line.startswith('rabbitmq_')}
        metrics = {field:int(values[field]) for field in FIELDS[job]}
        return dict(healthy=int(state=='healthy'), collected=1, **metrics)
    except Exception as error:
        print(job, type(error).__name__, flush=True)
        return dict(collected=0)


if __name__ == '__main__':
    with concurrent.futures.ThreadPoolExecutor(max_workers=3) as pool:
        result = dict(zip(FIELDS,pool.map(sample,FIELDS)))
    if os.getenv('CHECK_ONLY') == '1':
        print(json.dumps(result))
        raise SystemExit(int(not all(v['collected'] for v in result.values())))
    endpoint = urlsplit(next(v[9:] for v in json.loads(run('inspect','-f','{{json .Config.Env}}','argus-alloy'))
                             if v.startswith('PUSH_URL=')))
    assert endpoint.scheme == 'https' and endpoint.path == '/loki/api/v1/push'
    tls = Path('/opt/argus-logs/tls')
    context = ssl.create_default_context(cafile=str(tls/'server.crt'))
    context.load_cert_chain(tls/'client.crt',tls/'client.key')
    url = endpoint._replace(path='/argus/telemetry').geturl()
    post = urllib.request.Request(url,json.dumps(dict(at=time.time(),data=result)).encode(),
                                  {'Content-Type':'application/json'})
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}),urllib.request.HTTPSHandler(context=context))
    with opener.open(post,timeout=5) as response:
        assert response.status==204
