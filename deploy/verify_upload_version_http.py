"""Exercise the packaged application HTTP routes with Milvus and a disposable persistent volume."""
import hashlib
import json
import pathlib
import secrets
import subprocess
import sys
import tempfile
import time
import uuid
import zipfile

from verify_upload_version_milvus import run

CLIENT = r'''
import json,os,sys,urllib.request
path=sys.argv[1]
body=None
headers={'X-API-Key':os.environ['FIXTURE_KEY']}
if len(sys.argv)==3:
    boundary='argus-fixture-boundary'
    headers['Content-Type']='multipart/form-data; boundary='+boundary
    body=('--'+boundary+'\r\nContent-Disposition: form-data; name="file"; filename="fixture.md"\r\n'
          'Content-Type: text/markdown\r\n\r\n# '+sys.argv[2]+'\n\n'
          'Synthetic upload knowledge fixture for the Argus publication acceptance check. '+sys.argv[2]+
          '\r\n--'+boundary+'--\r\n').encode()
with urllib.request.urlopen(urllib.request.Request('http://argus:18081'+path,body,headers),timeout=15) as response:
    print(response.read().decode())
'''


def retry(operation, seconds=100):
    end = time.monotonic() + seconds
    last = None
    while time.monotonic() < end:
        try:
            result = operation()
            if result:
                return result
        except subprocess.CalledProcessError as error:
            last = error.stderr[-1500:]
        time.sleep(1)
    raise RuntimeError(f"Acceptance condition timed out {last or ''}")


def verify(jar, fixtures, image):
    prefix = 'argus-upload-http-' + uuid.uuid4().hex[:10]
    app, db, client, volume = (prefix + '-' + suffix for suffix in ('app', 'db', 'probe', 'state'))
    key = secrets.token_hex(24)
    cases = []
    with tempfile.TemporaryDirectory(prefix=prefix) as tmp:
        root = pathlib.Path(tmp)
        root.chmod(0o755)
        with zipfile.ZipFile(jar) as archive:
            archive.extractall(root, [n for n in archive.namelist() if n.startswith(('BOOT-INF/classes/', 'BOOT-INF/lib/'))])
        with zipfile.ZipFile(fixtures) as archive:
            archive.extractall(root / 'fixture')
        config = root / 'embed.yaml'
        config.write_text('listen-client-urls: http://0.0.0.0:2379\nadvertise-client-urls: http://127.0.0.1:2379\nquota-backend-bytes: 4294967296\n')
        run('network', 'create', '--internal', prefix)
        try:
            run('volume', 'create', volume)
            run('run', '--pull=never', '-d', '--name', db, '--network', prefix, '--network-alias', 'milvus',
                '--memory', '5g', '-v', f'{config}:/milvus/configs/embedEtcd.yaml:ro',
                '-e', 'ETCD_USE_EMBED=true', '-e', 'ETCD_DATA_DIR=/var/lib/milvus/etcd',
                '-e', 'ETCD_CONFIG_PATH=/milvus/configs/embedEtcd.yaml', '-e', 'COMMON_STORAGETYPE=local',
                image, 'milvus', 'run', 'standalone')
            retry(lambda: run('exec', db, 'curl', '--max-time', '2', '-fsS', 'http://127.0.0.1:9091/healthz'))
            run('run', '--pull=never', '-d', '--name', client, '--network', prefix, '-v', f'{volume}:/state',
                '-e', f'FIXTURE_KEY={key}', 'python:3.12-alpine', 'sleep', '600')
            run('exec', client, 'sh', '-c', 'mkdir -p /state/control && chown -R 1001:1001 /state')
            env = dict(APP_API_KEY=key, ALERTING_ENABLED='false', ALERT_ANALYSIS_ENABLED='false', FEISHU_ENABLED='false',
                       SESSION_STORE='memory', MANAGEMENT_HEALTH_REDIS_ENABLED='false', SPRING_AI_MCP_CLIENT_ENABLED='false',
                       SPRING_MAIN_LAZY_INITIALIZATION='true', DASHSCOPE_API_KEY='fixture-no-external-access',
                       MILVUS_URI='http://milvus:19530', MILVUS_COLLECTION_NAME='upload_http_fixture',
                       FILE_UPLOAD_PATH='/state/legacy', ARGUS_UPLOAD_VERSIONS_DIR='/state/versions',
                       ARGUS_UPLOAD_VERSIONS_DISPATCH_DELAY_MS='1000', ARGUS_UPLOAD_VERSIONS_CLEANUP='true',
                       ARGUS_UPLOAD_VERSIONS_MINIMUM_AGE='PT0S', ARGUS_UPLOAD_VERSIONS_CLEANUP_DELAY_MS='1000')

            def request(path, *args):
                return json.loads(run('exec', client, 'python', '-c', CLIENT, path, *args, timeout=22))

            def start():
                run('run', '--pull=never', '-d', '--name', app, '--network', prefix, '--network-alias', 'argus',
                    '--user', '1001:1001', '--memory', '1250m', '-v', f'{root}:/work:ro', '-v', f'{volume}:/state',
                    *[arg for k, v in env.items() for arg in ('-e', k+'='+v)], 'eclipse-temurin:17-jre', 'java', '-Xmx640m',
                    '-cp', '/work/fixture:/work/BOOT-INF/classes:/work/BOOT-INF/lib/*', 'argus.uat.UploadHttpFixture',
                    '--server.port=18081')
                def ready():
                    if run('inspect', '--format', '{{.State.Running}}', app).strip() != 'true':
                        raise RuntimeError('Fixture application exited before readiness')
                    return request('/actuator/health').get('status') == 'UP'
                retry(ready)

            def status(task):
                return request('/api/index/tasks/' + task)['data']['status']

            def submit(marker):
                data = request('/api/upload', marker)['data']
                if data.get('indexed') is not False:
                    raise AssertionError('Upload must return an asynchronous job')
                return data['taskId']

            def visible(marker):
                hits = request('/api/uat/upload-retrieval')
                if not hits or any(marker not in hit for hit in hits):
                    raise AssertionError('Unexpected visible content for ' + marker)

            def successful(task):
                state = status(task)
                if state == 'FAILED':
                    raise AssertionError('Index task failed ' + str(request('/api/index/tasks/' + task)['data'].get('failReason')))
                return state == 'SUCCESS'

            start()
            first = submit('OLD-FIXTURE')
            retry(lambda: successful(first))
            visible('OLD-FIXTURE')
            cases.append('multipart upload, status and first publication')
            run('exec', client, 'touch', '/state/control/pause')
            second = submit('NEW-FIXTURE')
            if status(second) != 'PENDING':
                raise AssertionError('Expected a pending job before restart')
            visible('OLD-FIXTURE')
            cases.append('pending same-name upload leaves old version searchable')
            run('stop', '--time', '30', app)
            run('rm', '-v', app)
            run('exec', client, 'rm', '/state/control/pause')
            start()
            retry(lambda: successful(second))
            visible('NEW-FIXTURE')
            cases.append('replacement container resumes task from the same named volume')
            def marked_attempts():
                return int(run('exec', client, 'python', '-c',
                               'import pathlib; print(len(list(pathlib.Path("/state/versions").glob("*.attempt"))))'))
            retry(lambda: marked_attempts() == 1)
            visible('NEW-FIXTURE')
            cases.append('cleanup removes retired attempt and preserves active content')
            run('stop', '--time', '30', app)
            run('rm', '-v', app)
            start()
            if status(second) != 'SUCCESS':
                raise AssertionError('Published task not retained')
            visible('NEW-FIXTURE')
            cases.append('second replacement retains completed status and new content')
        except Exception:
            logs = subprocess.run(['docker', 'logs', '--tail', '110', app], capture_output=True, text=True)
            print((logs.stdout + logs.stderr)[-14000:].replace(key, '[redacted]'), file=sys.stderr)
            raise
        finally:
            for name in (app, client, db):
                if subprocess.run(['docker', 'container', 'inspect', name], capture_output=True).returncode == 0:
                    run('rm', '-f', '-v', name)
            run('volume', 'rm', volume)
            run('network', 'rm', prefix)
    print(json.dumps(dict(sha256=hashlib.sha256(jar.read_bytes()).hexdigest(), cases=cases, cleaned=True), indent=2))


if __name__ == '__main__':
    verify(pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2]), sys.argv[3])
