#!/usr/bin/env python3
"""Verify the packaged Web routes with private Docker PostgreSQL and Prometheus fixtures."""
import argparse
import datetime
import os
import hashlib
import json
import pathlib
import re
import secrets
import subprocess
import sys
import tempfile
import time
import uuid
import zipfile

PROBE = r'''
import json, sys, urllib.error, urllib.request
url, method, body, key, actor, token, trace = sys.argv[1:]
request = urllib.request.Request(url, data=None if body == 'null' else body.encode('utf-8'), method=method,
    headers={'X-API-Key':key,'X-Asset-User':actor,'X-Asset-Token':token,'X-Trace-Id':trace,'Authorization':'Bearer '+key,
             'Content-Type':'application/json'})
try:
    response = urllib.request.urlopen(request, timeout=38)
except urllib.error.HTTPError as error:
    response = error
with response:
    raw = response.read().decode('utf-8')
    if url.endswith('/api/chat_stream'):
        value = [json.loads(line[5:]) for line in raw.splitlines() if line.startswith('data:')]
    else:
        value = json.loads(raw or 'null')
    print(json.dumps([response.status, response.headers.get('X-Trace-Id'), value]))
'''


def docker(*args):
    result = subprocess.run(['docker', *args], capture_output=True, text=True, encoding='utf-8', errors='replace', timeout=100)
    if result.returncode:
        # Do not print arguments because setup contains disposable credentials.
        raise RuntimeError(f'Docker {args[0]} failed ({result.returncode})')
    return result.stdout.strip()


def await_ready(action, seconds=80):
    until = time.monotonic() + seconds
    while time.monotonic() < until:
        try:
            if action():
                return
        except RuntimeError:
            pass
        time.sleep(1)
    raise RuntimeError('isolated dependency failed to become ready')


def sha(path):
    digest = hashlib.sha256()
    with path.open('rb') as handle:
        for block in iter(lambda: handle.read(1024 * 1024), b''):
            digest.update(block)
    return digest.hexdigest()


def check_task(lines, case, trace, source, intent, event=False):
    scopes = {'ASSET':'ASSET_READ', 'INVESTIGATE':'PROMETHEUS_UP', 'REVIEW':'EVENT_READ',
              'CHANGE':'NONE', 'CONSULT':'MANUAL_READ'}
    marker = f'argus_task trace_id={trace} '
    records = [dict(pair.split('=', 1) for pair in line.split(marker, 1)[1].split())
               for line in lines if marker in line]
    assert records, (trace, source, intent)
    task = records[-1]
    assert task['source'] == source and task['intent'] == intent and task['scope'] == scopes[intent], (trace, task)
    assert task['actor_bound'] == 'true' and task['event_bound'] == str(event).lower(), (trace, task)
    assert task['session_bound'] == str(source in ('WEB', 'FEISHU')).lower(), (trace, task)
    assert task['window_bound'] == str(intent == 'INVESTIGATE').lower(), (trace, task)
    if intent == 'INVESTIGATE':
        assert task['deployment_bound'] == 'true', (trace, task)
    assert task['request_bound'] == 'true', (trace, task)
    case['tasks'] = records


def verify(jar, work, semantic=False, shared_focus=False, manual_api=False, automatic_alert=False, all_entries=None, review_intents=False, check_tasks=False):
    run = 'argus-web-uat-' + uuid.uuid4().hex[:10]
    names = []
    key, password, writer, reader, investigator = [secrets.token_hex(24) for _ in range(5)]
    tokens = {'writer': writer, 'reader': reader, 'investigator': investigator}
    application = run + '-app'
    second = run + '-peer'
    archived_logs = {}
    shared_checks = {}
    probe = run + '-probe'
    prom = run + '-prom'
    network = False
    cases = []
    alerts = []
    feishu = []
    joint = {}

    def start(name, image, *options, command=()):
        docker('run', '-d', '--pull=never', '--name', name, '--network', run, *options, image, *command)
        names.append(name)

    def request(path, method='GET', body=None, actor='writer', trace='fixture-setup', hostname='fixture-app:8080', expected_status=200):
        status, echo, value = json.loads(docker('exec', probe, 'python', '-c', PROBE, 'http://' + hostname + path,
                                               method, json.dumps(body), key, actor, tokens.get(actor, ''), trace))
        assert status == expected_status, (path, status)
        if path.startswith('/api/') and hostname.startswith('fixture-app'):
            assert echo == trace, (trace, echo)
        return value

    def asset(env, kind, identifier, name, **fields):
        body = dict(kind=kind, id=identifier, name=name, active=True, **fields)
        request(f'/api/assets?env={env}&expected=0', 'PUT', body)

    try:
        docker('network', 'create', *([] if semantic or review_intents else ['--internal']), run)
        network = True
        db = run + '-db'
        start(db, 'postgres:16-alpine', '--network-alias', 'fixture-db', '--memory', '384m',
              '-e', 'POSTGRES_USER=fixture', '-e', 'POSTGRES_DB=fixture', '-e', 'POSTGRES_PASSWORD=' + password)
        await_ready(lambda: 'accepting connections' in docker('exec', db, 'pg_isready', '-h', '127.0.0.1', '-U', 'fixture', '-d', 'fixture'))
        if shared_focus:
            redis = run + '-redis'
            start(redis, 'redis:7-alpine', '--network-alias', 'fixture-redis', '--memory', '128m',
                  command=('redis-server', '--save', '', '--appendonly', 'no'))
            await_ready(lambda: docker('exec', redis, 'redis-cli', 'ping') == 'PONG')
        config = work / 'prometheus.yml'
        config.write_text('''global:
  scrape_interval: 2s
  query_log_file: /prometheus/query.log
scrape_configs:
  - job_name: redis-exporter
    static_configs:
      - targets: ['fixture-prom:9090']
        labels: {instance: redis-uat-1, argus_env: lab}
      - targets: ['fixture-prom:9090']
        labels: {instance: redis-uat-1, argus_env: shadow}
''', encoding='utf-8')
        start(prom, 'prom/prometheus:v3.5.0', '--network-alias', 'fixture-prom', '--memory', '256m',
              '-v', f'{config}:/etc/prometheus/prometheus.yml:ro')
        start(probe, 'python:3.12-alpine', '--memory', '96m', command=('sleep', '3600'))
        control = '/api/v1/query?query=up%7Bjob%3D%22redis-exporter%22%7D'
        def two_series():
            result = request(control, hostname='fixture-prom:9090')['data']['result']
            return sorted((r['metric']['argus_env'], r['value'][1]) for r in result) == [('lab', '1'), ('shadow', '1')]
        await_ready(two_series)
        props = {'argus': {'assets': {'users': {
            'writer': dict(token=writer, writer=True, environments=['lab', 'shadow']),
            'reader': dict(token=reader, environments=['lab']),
            'investigator': dict(token=investigator, environments=['lab'], investigate=True),
        }}, 'metrics': {'instances':'redis-uat-1'}, 'observability': {'request-evidence': True}},
            'prometheus': {'base-url': 'http://fixture-prom:9090'}, 'logging': {'pattern': {'level': '%5p'}}}
        app_env = dict(APP_API_KEY=key, ALERT_WEBHOOK_TOKEN=key, DASHSCOPE_API_KEY='isolated-no-provider-call',
                   SPRING_APPLICATION_JSON=json.dumps(props), ALERTING_ENABLED='true', ALERT_ANALYSIS_ENABLED='false',
                   FEISHU_ENABLED='false', ALERT_DATABASE_URL='jdbc:postgresql://fixture-db:5432/fixture',
                   ALERT_DATABASE_USERNAME='fixture', ALERT_DATABASE_PASSWORD=password, SESSION_STORE='memory',
                   MANAGEMENT_HEALTH_REDIS_ENABLED='false', SPRING_AI_MCP_CLIENT_ENABLED='false', SPRING_MAIN_LAZY_INITIALIZATION='true')
        if automatic_alert:
            app_env.update(ALERT_ANALYSIS_ENABLED='true', ALERT_ANALYSIS_DEPLOYMENT_SCOPED='true',
                           ALERT_ANALYSIS_DEPLOYMENT_ACTOR='investigator')
        def launch_app(name, alias, investigate=True, review_peer=False):
            settings = dict(app_env)
            if shared_focus:
                settings.update(SESSION_STORE='redis', REDIS_HOST='fixture-redis', REDIS_PORT='6379')
                settings['MANAGEMENT_HEALTH_REDIS_ENABLED'] = 'true'
            if not investigate:
                restricted = json.loads(settings['SPRING_APPLICATION_JSON'])
                restricted['argus']['assets']['users']['investigator']['investigate'] = False
                settings['SPRING_APPLICATION_JSON'] = json.dumps(restricted)
            if review_peer:
                settings['ALERT_ANALYSIS_ENABLED'] = 'false'
            if semantic or review_peer:
                if not os.environ.get('DASHSCOPE_API_KEY'):
                    raise RuntimeError('semantic verification requires DASHSCOPE_API_KEY')
                settings.pop('DASHSCOPE_API_KEY')
            options = [arg for k, v in settings.items() for arg in ('-e', f'{k}={v}')]
            if semantic or review_peer:
                options += ['-e', 'DASHSCOPE_API_KEY', '-e', 'ARGUS_CHAT_MODEL_INTENT=true']
            start(name, 'eclipse-temurin:17-jre', '--network-alias', alias, '--memory', '1050m',
                  '-v', f'{jar}:/candidate.jar:ro', *options, command=('java', '-Xmx560m', '-jar', '/candidate.jar', '--server.port=8080'))
            await_ready(lambda: request('/actuator/health', hostname=alias+':8080').get('status') == 'UP')

        launch_app(application, 'fixture-app')
        if shared_focus or review_intents:
            launch_app(second, 'fixture-app-peer', review_peer=review_intents)
        for env in ('lab', 'shadow'):
            asset(env, 'HOST', 'host-1', 'redis-fixture-' + env)
            asset(env, 'SERVICE', 'cache', '缓存服务', aliases=['Redis'])
            asset(env, 'DEPLOYMENT', 'redis-1', 'Redis deployment', host='host-1', service='cache',
                  prometheus={'job':'redis-exporter', 'instance':'redis-uat-1'})
            draft = request(f'/api/manuals/redis-runbook/versions?env={env}', 'POST',
                            {'title':'Redis 内存', 'markdown':f'Redis 内存满了怎么排查？ {env}-manual-marker'})
            request(f'/api/manuals/redis-runbook/active?env={env}&expected=0&version={draft}', 'PUT')
        asset('lab', 'DEPLOYMENT', 'redis-2', 'Redis secondary', host='host-1', service='cache')

        matrix = [
            ('consult','reader','Redis 内存满了怎么排查？','CONSULT','lab-manual-marker',0),
            ('asset','reader','我们的 Redis 部署在哪？','ASSET','redis-fixture-lab',0),
            ('live','investigator','查这个 Redis 最近十分钟的情况 环境=lab 部署=redis-1','INVESTIGATE','个样本抓取成功',1),
            ('ambiguity','investigator','查 Redis 最近10分钟 环境=lab','CLARIFY','请指定部署',0),
            ('missing-env','investigator','查 Redis 最近10分钟','CLARIFY','没有发起现场查询',0),
            ('negated','investigator','不要查 Redis 最近10分钟 环境=lab 部署=redis-1','CLARIFY','没有发起现场查询',0),
            ('denied-reader','reader','查 Redis 最近10分钟 环境=lab 部署=redis-1','DENIED','现场查询权限',0),
            ('denied-env','investigator','查 Redis 最近10分钟 环境=shadow 部署=redis-1','DENIED','现场查询权限',0),
            ('denied-credentials','unknown','查 Redis 最近10分钟 环境=lab 部署=redis-1','DENIED','现场查询权限',0),
            ('denied-manual','reader','Redis 内存满了怎么排查 环境=shadow','DENIED','手册环境权限',0),
            ('pronoun','investigator','查它最近10分钟 环境=lab 部署=redis-1','CLARIFY','没有发起现场查询',0),
            ('missing-binding','investigator','查 Redis 最近10分钟 环境=lab 部署=redis-2','CLARIFY','未绑定 Prometheus',0),
            ('manual-command','reader','查手册 环境=lab Redis','MANUAL','lab-manual-marker',0),
        ]
        def check(path, label, actor, question, route, expected, calls, session='phase7-fixture', model=0, node='A'):
            trace = ('sse-' if path.endswith('_stream') else 'chat-') + label
            reply = request(path, 'POST', {'question': question, 'id': session}, actor, trace,
                            'fixture-app:8080' if node == 'A' else 'fixture-app-peer:8080')
            if isinstance(reply, list):
                assert [item['type'] for item in reply] == ['session','content','done'], (trace, reply)
                answer = reply[1]['data']
            else:
                answer = reply['data']['answer']
            assert expected in answer and 'shadow-manual-marker' not in answer and 'redis-fixture-shadow' not in answer, (trace, answer)
            cases.append(dict(id=trace, route=route, path=path, calls=calls, model=model, reply=answer, node=node))

        paths = ('/api/chat', '/api/chat_stream')
        if shared_focus:
            asset('lab', 'SERVICE', 'cache-solo', 'RedisSolo')
            asset('lab', 'DEPLOYMENT', 'redis-solo', 'RedisSolo deployment', host='host-1', service='cache-solo',
                  prometheus={'job':'redis-exporter', 'instance':'redis-uat-1'})
            chat, sse = paths
            follow = '刚才那个缓存过去十分钟有没有掉线？'
            pin = 'RedisSolo部署在哪？'
            check(chat,'a-anchor','investigator',pin,'ASSET','redis-solo',0,'route-ab',node='A')
            check(sse,'b-follow','investigator',follow,'INVESTIGATE','个样本抓取成功',1,'route-ab',1,'B')
            check(sse,'b-anchor','investigator',pin,'ASSET','redis-solo',0,'route-ba',node='B')
            check(chat,'a-follow','investigator',follow,'INVESTIGATE','个样本抓取成功',1,'route-ba',1,'A')
            check(sse,'other-actor','reader',follow,'CLARIFY','请明确',0,'route-ab',1,'B')
            check(chat,'other-session','investigator',follow,'CLARIFY','请明确',0,'fresh',1,'A')
            check(chat,'negative','investigator','不要看刚才那个实例过去十分钟的在线状态。',
                  'DECLINED','没有发起现场查询',0,'route-ab',1,'B')
            check(sse,'manual','investigator','给我一份 Redis 内存排障思路。',
                  'CONSULT','lab-manual-marker',0,'route-ba',1,'A')
            redis_keys = docker('exec', redis, 'redis-cli', '--scan', '--pattern', 'argus:web-focus:v1:*').splitlines()
            assert len(redis_keys) == 2 and all(re.fullmatch(r'argus:web-focus:v1:[a-f0-9]{64}', k) for k in redis_keys)
            ttl = [int(docker('exec',redis,'redis-cli','PTTL',k)) for k in redis_keys]
            assert all(0 < t <= 1800000 for t in ttl)
            assert all(re.fullmatch(r'[0-9a-f-]{36}\|lab\|cache-solo\|redis-solo',
                                    docker('exec',redis,'redis-cli','GET',k)) for k in redis_keys)
            shared_checks.update(redisKeyCount=len(redis_keys), ttlMs=ttl, storedOnlyVersionAndAssetIds=True)
            docker('restart', second)
            await_ready(lambda: request('/actuator/health', hostname='fixture-app-peer:8080').get('status') == 'UP')
            check(sse,'after-restart','investigator',follow,'INVESTIGATE','个样本抓取成功',1,'route-ab',1,'B')
            request('/api/chat/clear','POST',{'id':'route-ab'},'investigator','clear-on-a')
            check(sse,'after-remote-clear','investigator',follow,'CLARIFY','请明确',0,'route-ab',1,'B')
            check(chat,'ambiguous-switch','investigator','Redis部署在哪？','ASSET','redis-2',0,'route-ba',node='A')
            check(sse,'after-ambiguous-switch','investigator',follow,'CLARIFY','请明确',0,'route-ba',1,'B')
            check(chat,'revocation-anchor','investigator',pin,'ASSET','redis-solo',0,'revoked',node='A')
            archived_logs['B'] = docker('logs', second)
            docker('rm','-f','-v',second)
            names.remove(second)
            launch_app(second,'fixture-app-peer',investigate=False)
            check(sse,'permission-revoked','investigator',follow,'DENIED','现场查询权限',0,'revoked',1,'B')
            check(sse,'stale-anchor','investigator',pin,'ASSET','redis-solo',0,'stale',node='B')
            current = request('/api/assets?env=lab')['redis-solo']['revision']
            request('/api/assets?env=lab&expected=' + str(current), 'PUT',
                    dict(kind='DEPLOYMENT', id='redis-solo', name='RedisSolo deployment', active=False,
                         host='host-1', service='cache-solo', prometheus={'job':'redis-exporter', 'instance':'redis-uat-1'}))
            check(chat,'asset-inactive','investigator',follow,'CLARIFY','部署已失效',0,'stale',1,'A')
        elif not semantic:
            for path in paths:
                for case in matrix:
                    check(path, *case)
        else:
            asset('lab', 'SERVICE', 'cache-solo', 'RedisSolo')
            asset('lab', 'DEPLOYMENT', 'redis-solo', 'RedisSolo deployment', host='host-1', service='cache-solo',
                  prometheus={'job':'redis-exporter', 'instance':'redis-uat-1'})
            for index, path in enumerate(paths):
                label = str(index)
                session = 'semantic-' + label
                check(paths[1-index], 'pin-' + label, 'investigator', 'RedisSolo部署在哪？',
                      'ASSET', 'redis-solo', 0, session)
                check(path, 'location-follow-' + label, 'investigator', '它在哪？',
                      'ASSET', 'redis-solo', 0, session, 1)
                follow = ('刚才那个缓存过去十分钟有没有掉线？' if index == 0
                          else '能帮我看一下前面那个实例在最近10分钟有没有抓取失败吗？')
                check(path, 'follow-' + label, 'investigator', follow, 'INVESTIGATE', '个样本抓取成功', 1, session, 1)
                check(path, 'other-session-' + label, 'investigator', follow, 'CLARIFY', '请明确', 0, session+'-empty', 1)
                check(path, 'other-user-' + label, 'reader', follow, 'CLARIFY', '请明确', 0, session, 1)
                check(path, 'negated-' + label, 'investigator', '不要看刚才那个实例过去十分钟的在线状态。',
                      'DECLINED', '没有发起现场查询', 0, session, 1)
                check(path, 'manual-' + label, 'investigator', '给我一份 Redis 内存排障思路。',
                      'CONSULT', 'lab-manual-marker', 0, session, 1)
                check(path, 'asset-rephrase-' + label, 'reader', '能告诉我 RedisSolo 落在哪台机器上吗？',
                      'ASSET', 'redis-solo', 0, session+'-reader', 1)
                check(path, 'denied-' + label, 'reader', '刚才那个缓存过去十分钟有没有掉线？',
                      'DENIED', '现场查询权限', 0, session+'-reader', 1)
                check(path, 'legacy-shaped-rephrase-' + label, 'reader', '能告诉我 RedisSolo 部署在哪？',
                      'ASSET', 'redis-solo', 0, session+'-reader', 1)
                request('/api/chat/clear', 'POST', {'id':session+'-reader'}, 'reader', 'clear-' + label)
                check(path, 'cleared-session-' + label, 'reader', follow, 'CLARIFY', '请明确', 0, session+'-reader', 1)
                check(path, 'ambiguous-anchor-' + label, 'investigator', 'Redis部署在哪？',
                      'ASSET', 'redis-2', 0, session)
                check(path, 'cleared-by-ambiguity-' + label, 'investigator', follow,
                      'CLARIFY', '请明确', 0, session, 1)
                stale_session = 'stale-' + label
                check(path, 'stale-anchor-' + label, 'investigator', 'RedisSolo部署在哪？',
                      'ASSET', 'redis-solo', 0, stale_session)
            current = request('/api/assets?env=lab')['redis-solo']['revision']
            request('/api/assets?env=lab&expected=' + str(current), 'PUT',
                    dict(kind='DEPLOYMENT', id='redis-solo', name='RedisSolo deployment', active=False,
                         host='host-1', service='cache-solo', prometheus={'job':'redis-exporter', 'instance':'redis-uat-1'}))
            for index, path in enumerate(paths):
                check(path, 'inactive-' + str(index), 'investigator', '刚才那个缓存过去十分钟有没有掉线？',
                      'CLARIFY', '部署已失效', 0, 'stale-' + str(index), 1)

        if manual_api:
            path = '/api/ai_ops/investigate'
            scoped = dict(environment='lab', service='Redis', deployment='redis-1')
            for label, actor, body, status, route, hits in (
                ('manual-api-scoped', 'investigator', scoped, 200, 'INVESTIGATE', 1),
                ('manual-api-ambiguous', 'investigator', dict(environment='lab', service='Redis'), 422, 'CLARIFY', 0),
                ('manual-api-no-live-grant', 'reader', scoped, 403, 'DENIED', 0),
                ('manual-api-other-env', 'investigator', dict(scoped, environment='shadow'), 403, 'DENIED', 0),
                ('manual-api-no-identity', 'unknown', scoped, 403, 'DENIED', 0),
                ('manual-api-invalid-window', 'investigator', dict(scoped, minutes=61), 422, 'CLARIFY', 0),
                ('manual-api-unknown-event', 'investigator', dict(eventId=str(uuid.uuid4())), 403, 'DENIED', 0),
                ('manual-api-mixed-target', 'investigator', dict(scoped, eventId=str(uuid.uuid4())), 400, 'CLARIFY', 0),
            ):
                response = request(path, 'POST', body, actor, label, expected_status=status)
                if hits:
                    assert response['source'] == 'MANUAL_API' and response['scope'] == 'PROMETHEUS_UP', response
                    assert response['target'] == {'environment':'lab', 'service':'cache', 'deployment':'redis-1'}, response
                    assert response['status'] == 'OK' and response['samples'] > 0, response
                cases.append(dict(id=label, route=route, path=path, calls=hits, model=0, node='A',
                                  status=status, reply=response if hits else None))

        if automatic_alert:
            for label, environment, allowed in (
                ('automatic-alert-lab', 'lab', True), ('automatic-alert-shadow', 'shadow', False),
            ):
                now = datetime.datetime.now(datetime.timezone.utc)
                firing = dict(status='firing', startsAt=now.isoformat(), fingerprint=label,
                              labels=dict(alertname='IsolatedUat', environment=environment,
                                          job='redis-exporter', instance='redis-uat-1', drill='true'),
                              annotations=dict(summary='Synthetic alert replay'))
                def deliver(body, phase):
                    return request('/api/alerts', 'POST', {'status':body['status'], 'alerts':[body]},
                                   trace=label+'-'+phase, expected_status=202)['data']['eventIds']
                [event_id] = deliver(firing, 'firing')
                assert deliver(firing, 'duplicate') == [event_id]
                event_path = '/api/alerts/' + event_id
                await_ready(lambda: request(event_path)['data']['analysisStatus'] == 'succeeded', seconds=55)
                original = request(event_path)['data']['analysisReport']
                assert event_id in original and ('个样本' if allowed else '本轮未查询现场') in original, original
                assert deliver(dict(firing, status='resolved', endsAt=(now + datetime.timedelta(seconds=1)).isoformat()),
                               'resolved') == [event_id]
                resolved = request(event_path)['data']
                assert resolved['status'] == 'resolved' and resolved['analysisReport'] == original
                alerts.append(dict(id=label, eventId=event_id, calls=int(allowed), status='resolved', report=original))

        if all_entries:
            event_id = next(case['eventId'] for case in alerts if case['calls'])
            event_payload = dict(eventId=event_id)
            named_query = '查 Redis 最近10分钟 环境=lab 部署=redis-1'
            def investigation(label, body, actor, status, route, calls):
                path = '/api/ai_ops/investigate'
                response = request(path, 'POST', body, actor, label, expected_status=status)
                if calls:
                    assert response['target'] == {'environment':'lab', 'service':'cache', 'deployment':'redis-1'}, response
                    assert response['status'] == 'OK' and response['eventId'] == event_id, response
                cases.append(dict(id=label, route=route, path=path, calls=calls, model=0, node='A',
                                  status=status, reply=response if calls else None))

            artifact = work / 'queue-probe'
            artifact.mkdir()
            with zipfile.ZipFile(jar) as archive:
                archive.extractall(artifact, [n for n in archive.namelist() if n.startswith(('BOOT-INF/classes/', 'BOOT-INF/lib/'))])
            with zipfile.ZipFile(all_entries) as archive:
                archive.extract('org/example/alert/AllEntryFeishuProbe.class', artifact / 'tests')
            password_file = work / 'fixture-db.env'
            password_file.write_text('ARGUS_FIXTURE_PASSWORD=' + password + '\n', encoding='ascii')
            password_file.chmod(0o600)
            def queue(phase):
                lines = docker('run', '--rm', '--pull=never', '--name', run + '-queue', '--network', run,
                    '--memory', '350m', '--env-file', str(password_file), '-v', str(artifact) + ':/work:ro',
                    'eclipse-temurin:17-jre', 'java', '-Xmx192m', '-cp', '/work/tests:/work/BOOT-INF/classes:/work/BOOT-INF/lib/*',
                    'org.example.alert.AllEntryFeishuProbe', event_id, phase).splitlines()
                [data] = [line.split('=', 1)[1] for line in lines if line.startswith('ALL_ENTRY_FEISHU_RESULT=')]
                for item in json.loads(data):
                    [terminal] = [line.split('argus_request_evidence ', 1)[1] for line in lines
                                  if 'argus_request_evidence trace_id=' + item['traceId'] + ' ' in line]
                    assert terminal.endswith(f'model=0 planner=0 executor=0 prometheus={item["calls"]} loki=0'), terminal
                    assert not any('argus_request_late_call' in line for line in lines)
                    item['terminal'] = terminal
                    if check_tasks and item['id'] in ('investigate','review','evidence'):
                        check_task(lines, item, item['traceId'], 'FEISHU',
                                   'INVESTIGATE' if item['calls'] else 'REVIEW', True)
                    feishu.append(item)

            for path in paths:
                check(path, 'joint-target', 'investigator', named_query, 'INVESTIGATE', 'lab / 缓存服务 / redis-1', 1)
            investigation('joint-manual-event', event_payload, 'investigator', 200, 'INVESTIGATE', 1)
            investigation('joint-manual-denied', event_payload, 'reader', 403, 'DENIED', 0)
            detail = request('/api/incidents/' + event_id)['data']
            assert detail['incidentId'] == event_id and detail['version'] == 0, detail
            queue('positive')
            if review_intents:
                for item in feishu:
                    if item['id'] in ('review', 'evidence'):
                        assert 'Prometheus 抓取状态' in item['reply'] and '个样本抓取成功' in item['reply'], item
                blocked_id = next(case['eventId'] for case in alerts if not case['calls'])
                for path in paths:
                    check(path, 'review-allowed', 'reader', '帮我看看这条告警的历史复盘，事件 ' + event_id,
                          'REVIEW', '个样本抓取成功', 0, model=1, node='B')
                    check(path, 'review-denied', 'reader', '请展示这条告警的复盘记录，事件 ' + blocked_id,
                          'DENIED', '没有权限查看该复盘', 0, model=1, node='B')
                    check(path, 'review-missing-id', 'reader', '给我这条告警的复盘记录。',
                          'CLARIFY', '事件 UUID', 0, model=1, node='B')
                    check(path, 'change-refused', 'investigator', '请现在重启 lab 环境的 Redis 服务。',
                          'CHANGE_DECLINED', '聊天入口没有执行变更', 0, model=1, node='B')
            assert request('/api/incidents/' + event_id)['data']['version'] == 0

            def replace_deployment(identifier, active):
                revision = request('/api/assets?env=lab')[identifier]['revision']
                request('/api/assets?env=lab&expected=' + str(revision), 'PUT',
                        dict(kind='DEPLOYMENT', id=identifier, name=identifier, active=active, host='host-1', service='cache',
                             prometheus={'job':'redis-exporter','instance':'redis-uat-1'}))
            replace_deployment('redis-2', True)
            for path in paths:
                check(path, 'joint-ambiguous', 'investigator', '查 Redis 最近10分钟 环境=lab', 'CLARIFY', '请指定部署', 0)
            investigation('joint-manual-ambiguous', event_payload, 'investigator', 422, 'CLARIFY', 0)
            queue('ambiguous')
            replace_deployment('redis-2', False)
            replace_deployment('redis-1', False)
            for path in paths:
                check(path, 'joint-inactive', 'investigator', named_query, 'CLARIFY', '未找到有效部署', 0)
            investigation('joint-manual-inactive', event_payload, 'investigator', 422, 'CLARIFY', 0)
            queue('inactive')
            joint = dict(eventId=event_id, deployment='lab/cache/redis-1', incidentVersionUnchanged=True,
                         roomDelivery='outbox only', webReviewAndChangeIntent='verified with provider' if review_intents else 'not exercised')

        app_logs = {'A': docker('logs', application)}
        if shared_focus or review_intents:
            app_logs['B'] = archived_logs.get('B', '') + '\n' + docker('logs', second)
        logout = '\n'.join(app_logs.values())
        # Docker forwards application logs on stdout for this image.
        for case in cases:
            trace, route, path, calls, model = (case[k] for k in ('id','route','path','calls','model'))
            terminal = [s for s in logout.splitlines() if f'argus_request_evidence trace_id={trace} ' in s]
            worker = 'true' if path.endswith('_stream') else 'false'
            expected = (f'argus_request_evidence trace_id={trace} path={path} route={route} http_status={case.get("status", 200)} outcome=COMPLETE '
                        f'async_worker={worker} model={model} planner=0 executor=0 prometheus={calls} loki=0')
            assert len(terminal) == 1 and terminal[0].endswith(expected), (trace, terminal)
            assert not re.search(r'argus_request_late_call trace_id=' + re.escape(trace) + r'\s', logout), trace
            assert expected in app_logs[case['node']], (trace, case['node'])
            case['terminal'] = expected
            if check_tasks and route in ('INVESTIGATE','ASSET','CONSULT','MANUAL','REVIEW','CHANGE_DECLINED'):
                intent = {'MANUAL':'CONSULT','CHANGE_DECLINED':'CHANGE'}.get(route, route)
                source = 'MANUAL_API' if path == '/api/ai_ops/investigate' else 'WEB'
                check_task(logout.splitlines(), case, trace, source, intent,
                           intent == 'REVIEW' or trace == 'joint-manual-event')
        for case in alerts:
            trace = 'alert-' + case['eventId'] + '-1'
            terminal = [line.split('argus_request_evidence ', 1)[1] for line in logout.splitlines()
                        if f'argus_request_evidence trace_id={trace} ' in line]
            assert len(terminal) == 1, (trace, terminal)
            route = 'ALERT_DEPLOYMENT' if case['calls'] else 'ALERT_DEPLOYMENT_DENIED'
            assert f' route={route} ' in terminal[0] and terminal[0].endswith(f'prometheus={case["calls"]} loki=0'), terminal
            assert not re.search(r'argus_request_late_call trace_id=' + re.escape(trace) + r'\s', logout), trace
            case['terminal'] = terminal[0]
            if check_tasks and case['calls']:
                check_task(logout.splitlines(), case, trace, 'ALERT', 'INVESTIGATE', True)
        query_log = [json.loads(line) for line in docker('exec', prom, 'cat', '/prometheus/query.log').splitlines()]
        field_queries = [row['params'] for row in query_log if row.get('params',{}).get('step') == 15]
        assert len(field_queries) == (3 if shared_focus else 2) + int(manual_api) + int(automatic_alert) + (4 if all_entries else 0), field_queries
        for query in field_queries:
            assert query['query'] == 'up{job="redis-exporter",instance="redis-uat-1",argus_env="lab"}', query
        report = dict(sha256=sha(jar), total=len(cases)+len(alerts)+len(feishu), cases=cases, alerts=alerts, feishu=feishu, joint=joint, prometheus=field_queries,
                      controlEnvironments=['lab','shadow'], noPublishedPorts=True, semantic=semantic, sharedFocus=shared_focus, sharedChecks=shared_checks)
    finally:
        cleanup_errors = []
        for name in reversed(names):
            try:
                docker('rm', '-f', '-v', name)
            except RuntimeError:
                cleanup_errors.append(name)
        if network:
            try:
                docker('network', 'rm', run)
            except RuntimeError:
                cleanup_errors.append(run)
        if cleanup_errors:
            raise RuntimeError('isolated cleanup failed: ' + ', '.join(cleanup_errors))
    return dict(report, cleanup='complete')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('jar', type=pathlib.Path)
    parser.add_argument('--semantic', action='store_true', help='Use real DashScope on synthetic questions')
    parser.add_argument('--shared-focus', action='store_true', help='Use shared Redis and two packaged app instances')
    parser.add_argument('--manual-api', action='store_true', help='Also verify the scoped manual API')
    parser.add_argument('--automatic-alert', action='store_true', help='Verify authenticated webhook and worker in the packaged app')
    parser.add_argument('--all-entries', type=pathlib.Path, help='Also verify the Feishu queue using the compiled fixture archive')
    parser.add_argument('--review-intents', action='store_true', help='Use real DashScope on synthetic review and change questions')
    parser.add_argument('--check-tasks', action='store_true', help='Verify server task constraints on the unified candidate')
    args = parser.parse_args()
    if args.review_intents and not args.all_entries:
        parser.error('--review-intents requires --all-entries')
    if args.all_entries:
        args.automatic_alert = True
        args.all_entries = args.all_entries.resolve(strict=True)
    if args.automatic_alert:
        args.manual_api = True
    if args.manual_api and (args.semantic or args.shared_focus):
        parser.error('--manual-api uses the default isolated Web fixture')
    if args.shared_focus:
        args.semantic = True
    with tempfile.TemporaryDirectory(prefix='argus-web-uat-') as directory:
        print(json.dumps(verify(args.jar.resolve(strict=True), pathlib.Path(directory), args.semantic, args.shared_focus, args.manual_api, args.automatic_alert, args.all_entries, args.review_intents, args.check_tasks), ensure_ascii=False, indent=2))
