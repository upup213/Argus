"""Replay managed manual context against PostgreSQL with synthetic model and metrics."""
import hashlib
import json
import os
import pathlib
import subprocess
import argparse
import re
import tempfile
import uuid
import zipfile
from verify_upload_version_milvus import run
from verify_upload_version_http import retry


def verify(jar, fixture, automatic=False, memory=False, real_model=False):
    database = 'argus_replay_memory' if memory or real_model else 'argus_replay_joint'
    name = 'argus-joint-replay-' + uuid.uuid4().hex[:10]
    db, runner = name + '-db', name + '-java'
    with tempfile.TemporaryDirectory(prefix=name) as tmp:
        root = pathlib.Path(tmp)
        with zipfile.ZipFile(jar) as archive:
            archive.extractall(root, [n for n in archive.namelist() if n.startswith(('BOOT-INF/classes/', 'BOOT-INF/lib/'))])
        with zipfile.ZipFile(fixture) as archive:
            archive.extractall(root / 'tests')
        agent = next((root / 'tests/lib').glob('byte-buddy-agent-*.jar'))
        model_args = []
        if real_model:
            token = os.environ.get('DASHSCOPE_API_KEY', '')
            if not token or any(c.isspace() for c in token):
                raise ValueError('Valid DASHSCOPE_API_KEY required')
            env_file = root / 'provider.env'
            env_file.touch(mode=0o600)
            env_file.write_text('DASHSCOPE_API_KEY=' + token + '\n', encoding='utf8')
            model_args = ['--env-file', str(env_file)]
        run('network', 'create', *([] if real_model else ['--internal']), name)
        try:
            run('run', '--pull=never', '-d', '--name', db, '--network', name, '--memory', '512m',
                '-e', 'POSTGRES_USER=argustest', '-e', 'POSTGRES_DB=' + database,
                '-e', 'POSTGRES_HOST_AUTH_METHOD=trust', 'postgres:16-alpine', '-c', 'listen_addresses=127.0.0.1')
            retry(lambda: run('exec', db, 'pg_isready', '-h', '127.0.0.1', '-U', 'argustest', '-d', database))
            try:
                output = run('run', '--pull=never', '--rm', '--name', runner, '--network', 'container:' + db,
                             '--memory', '850m', *model_args, '-v', f'{root}/BOOT-INF:/work/BOOT-INF:ro',
                             '-v', f'{root}/tests:/work/tests:ro', '-e',
                             'ARGUS_REPLAY_JDBC=jdbc:postgresql://localhost:5432/' + database,
                             'eclipse-temurin:17-jre', 'java', '-Xmx512m', '-javaagent:/work/tests/lib/' + agent.name,
                             '-cp', '/work/tests:/work/tests/lib/*:/work/BOOT-INF/classes:/work/BOOT-INF/lib/*',
                             'org.example.alert.IncidentRecallModelProbe' if real_model else
                             'org.example.alert.IncidentRecallReplayTest' if memory else 'org.example.alert.AlertManualJointProbe', *(['--automatic'] if automatic else []), timeout=480 if real_model else 150)
            except subprocess.CalledProcessError as exc:
                raise RuntimeError(exc.stdout[-3500:] + exc.stderr[-3500:]) from None
            if real_model:
                prefix = 'INCIDENT_RECALL_MODEL_ROW='
                rows = [json.loads(line[len(prefix):]) for line in output.splitlines() if line.startswith(prefix)]
                assert len(rows) == 6, 'Incomplete model evaluation'
                return dict(sha256=hashlib.sha256(jar.read_bytes()).hexdigest(),
                            fixtureSha256=hashlib.sha256(fixture.read_bytes()).hexdigest(),
                            rows=rows, historyVersion=2, cleaned=True, postgres='16', model='real DashScope',
                            telemetry='loopback metrics and synthetic logs')
            if memory:
                if 'INCIDENT_RECALL_PASS' not in output or 'INCIDENT_RECALL_SUPERVISOR_PASS' not in output:
                    raise AssertionError('Missing incident recall completion marker')
                return dict(sha256=hashlib.sha256(jar.read_bytes()).hexdigest(),
                            fixtureSha256=hashlib.sha256(fixture.read_bytes()).hexdigest(),
                            cleaned=True, postgres='16', result='INCIDENT_RECALL_PASS',
                            supervisor='INCIDENT_RECALL_SUPERVISOR_PASS', model='scripted choices',
                            telemetry='loopback metrics and synthetic logs')
            if ('ALERT_MANUAL_JOINT_PASS' not in output or 'SHARED_INVESTIGATION_PASS' not in output
                    or (automatic and 'AUTOMATIC_DEPLOYMENT_INVESTIGATION_PASS' not in output)):
                raise AssertionError('Replay did not report completion')
            terminals = [line.split('argus_request_evidence ', 1)[1] for line in output.splitlines()
                         if 'argus_request_evidence ' in line and ' route=ALERT_DEPLOYMENT' in line]
            if automatic:
                assert len(terminals) == 6 and len({line.split()[0] for line in terminals}) == 6, terminals
                admitted = [line for line in terminals if ' route=ALERT_DEPLOYMENT ' in line]
                denied = [line for line in terminals if ' route=ALERT_DEPLOYMENT_DENIED ' in line]
                assert len(admitted) == 1 and len(denied) == 5, terminals
                assert re.search(r'async_worker=true model=\d+ planner=0 executor=\d+ prometheus=1 loki=0$', admitted[0]), terminals
                assert all(line.endswith('async_worker=true model=0 planner=0 executor=0 prometheus=0 loki=0') for line in denied), terminals
                assert 'argus_request_late_call ' not in output
        finally:
            subprocess.run(['docker', 'rm', '-f', '-v', runner], capture_output=True)
            if subprocess.run(['docker', 'container', 'inspect', db], capture_output=True).returncode == 0:
                run('rm', '-f', '-v', db)
            run('network', 'rm', name)
    print(json.dumps(dict(sha256=hashlib.sha256(jar.read_bytes()).hexdigest(), cleaned=True,
                          cases=['bound alert uses only current handoff', 'unbound alert receives no private manual',
                                 'firing and recovery remain on the original event',
                                 'manual API event and named targets and Feishu outbox share deployment scope',
                                 'Feishu duplicate, wrong chat, unmapped identity and read-only identity issue no requests',
                                 'shadow environment, revoked permission, replica ambiguity and changed binding issue no requests'],
                          automaticCases=(['one deployment query for duplicate firing, same event on recovery',
                              'denied environment, conflicting or missing labels, revoked grant, ambiguous replicas',
                              'no legacy tools, snapshots, Loki or model calls in scoped mode'] if automatic else []),
                          automaticTerminals=terminals, model='synthetic', telemetry='loopback fixture', postgres='16'), indent=2))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('jar', type=pathlib.Path)
    parser.add_argument('fixture', type=pathlib.Path)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--automatic', action='store_true')
    mode.add_argument('--memory', action='store_true')
    mode.add_argument('--real-model', action='store_true')
    args = parser.parse_args()
    result = verify(args.jar, args.fixture, args.automatic, args.memory, args.real_model)
    if result:
        print(json.dumps(result, indent=2))
