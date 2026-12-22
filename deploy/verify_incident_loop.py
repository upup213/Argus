"""Private phase 8 integration test. No published ports, real outbound model, local notice sink only."""
import json, os, pathlib, secrets, sys, tempfile, time, uuid, zipfile
from verify_web_intent import docker, await_ready, sha, PROBE

EXPORTER = '''from http.server import BaseHTTPRequestHandler, HTTPServer
class Handler(BaseHTTPRequestHandler):
 def do_GET(self):
  value=open('/state/value').read().strip() or '0'
  self.send_response(200); self.send_header('Content-Type','text/plain; version=0.0.4'); self.end_headers()
  self.wfile.write(('hikaricp_connections_pending '+value+'\\n').encode())
HTTPServer(('0.0.0.0',8000),Handler).serve_forever()'''
PROM = '''global:
  scrape_interval: 2s
  evaluation_interval: 2s
  query_log_file: /prometheus/query.log
alerting:
  alertmanagers:
    - static_configs:
        - targets: ['am:9093']
rule_files: ['/etc/prometheus/loop.yml']
scrape_configs:
  - job_name: seckill
    static_configs:
      - targets: ['signal:8000']
        labels: {instance: loop-01, argus_env: lab}
'''
RULE = '''groups:
- name: isolated
  rules:
  - alert: LoopPending
    expr: hikaricp_connections_pending{job="seckill"} > 0
    labels: {environment: lab, service: seckill, symptom: timeout, version: v1}
    annotations: {metric: PENDING, summary: Synthetic pending sample, businessTraceId: 'loop-uat-{{ $value }}'}
'''
AM = '''route:
  receiver: local
  group_wait: 1s
  group_interval: 2s
  repeat_interval: 5m
receivers:
  - name: local
    webhook_configs:
      - url: http://fixture-app:8080/api/alerts
        send_resolved: true
        http_config:
          authorization:
            credentials: "%s"
'''

UPLOAD = r"""
import os, sys, urllib.request, json
body=('--loop-doc\r\nContent-Disposition: form-data; name="file"; filename="loop.md"\r\n'
      'Content-Type: text/markdown\r\n\r\nRunbook LoopPending PENDING 核对当前连接等待数和日志，未确认根因时保留待验证。\r\n--loop-doc--\r\n').encode()
req=urllib.request.Request('http://fixture-app:8080/api/upload',body,{'Content-Type':'multipart/form-data; boundary=loop-doc','X-API-Key':sys.argv[1]})
print(json.load(urllib.request.urlopen(req,timeout=45))['data']['taskId'])
"""

def verify(jar, probe_class, work, vector=False):
    if not __debug__ or not os.environ.get('DASHSCOPE_API_KEY'):
        raise RuntimeError('Assertions and model access required')
    prefix='argus-loop-'+uuid.uuid4().hex[:12]
    names=[]
    key,password,actor=[secrets.token_hex(24) for _ in range(3)]
    def start(alias,image,mb,*options,cmd=()):
        name=prefix+'-'+alias
        names.append(name)
        docker('run','--pull=never','-d','--network',prefix,'--network-alias',alias,'--name',name,
               '--memory',str(mb)+'m',*options,image,*cmd)
        return name
    def sql(q):
        return docker('exec',db,'psql','-U','fixture','-d','fixture','-At','-c',q)
    def api(path,method='GET',body=None,status=200,user='writer'):
        code,_,value=json.loads(docker('exec',probe,'python','-c',PROBE,'http://fixture-app:8080'+path,
                                      method,json.dumps(body),key,user,actor,uuid.uuid4().hex))
        assert code==status,(path,code)
        return value
    def notices(event):
        output=docker('run','--rm','--pull=never','--network',prefix,'--name',prefix+'-sink','--memory','220m',
                      '-v',f'{work}/classes:/classes:ro','-e','ARGUS_FIXTURE_PASSWORD='+password,'eclipse-temurin:17-jre',
                      'java','-Xmx110m','-cp','/classes:/classes/BOOT-INF/classes:/classes/BOOT-INF/lib/*',
                      'org.example.alert.IncidentLoopNoticeProbe',event)
        if event!='register':
            return json.loads(next(x.split('=',1)[1] for x in output.splitlines() if x.startswith('LOCAL_NOTICES=')))
    def signal(n):
        tmp=work/'signal'/'next'; tmp.write_text(str(n)); tmp.replace(work/'signal'/'value')
    def wait_event(n):
        await_ready(lambda: sql('select count(*) from alert_events')==str(n),85)
        event=str(uuid.UUID(sql('select id from alert_events order by starts_at desc limit 1')))
        path='/api/alerts/'+event
        await_ready(lambda: api(path)['data']['analysisStatus'] in ('succeeded','dead'),110)
        data=api(path)['data']
        assert data['analysisStatus']=='succeeded' and data['status']=='firing',data['analysisStatus']
        assert json.loads(data['annotationsJson'])['businessTraceId']==f'loop-uat-{n}'
        messages=notices(event)
        assert set(messages)=={'analysis','firing'}
        analysis=messages['analysis']
        assert all(t in analysis for t in ('内部文档已命中','连接等待数','日志查询返回 1 条','检索参考',
                    '历史案例未命中' if n==1 else '历史案例命中 1 条，当前根因待验证'))
        assert not any(t in analysis for t in ('未取得可用证据','HISTORICAL_ONLY','FIXTURE_REMEDY'))
        signal(0)
        await_ready(lambda: api(path)['data']['status']=='resolved',75)
        recovered=api(path)['data']
        assert recovered['analysisReport']==data['analysisReport'] and recovered['endsAt']
        done=notices(event); assert list(done)==['resolved']; messages.update(done)
        steps=api(path+'/trace')['data']['steps']
        def hit(stage,outcome,text):
            return any(s['stage']==stage and s['outcome']==outcome and text in s['detail'] for s in steps)
        for phase in ('firing','resolved'):
            assert hit('webhook',phase,'requestId='),phase
        assert 'degraded=true' not in data['analysisReport'] and not any(s['outcome']=='TIMEOUT' for s in steps)
        assert hit('executor','OK','queryInternalDocs ref=loop.md#'), 'internal docs'
        assert hit('managed-manual','found','loop-book@1#'), 'manual'
        assert hit('executor','OK','queryMetricRange metric=PENDING') and hit('executor','OK','queryLogsByTraceId') and hit('log-window','COMPLETE','rows=1'), 'field'
        assert hit('decision','model','check=history'), 'history choice'
        assert hit('executor','EMPTY' if n==1 else 'OK','recallIncidentReferences cases='+str(n-1)), 'history result'
        assert 'TimeoutError' in data['analysisReport']
        return dict(event=event,businessTraceId=f'loop-uat-{n}',startsAt=data['startsAt'],endsAt=recovered['endsAt'],report=data['analysisReport'],
                    notices=messages,steps=steps)
    (work/'signal').mkdir(); signal(0)
    (work/'books').mkdir()
    (work/'books/loop.md').write_text('Runbook LoopPending PENDING 核对当前连接等待数和日志，未确认根因时保留待验证。',encoding='utf8')
    for f,text in [('prom.yml',PROM),('loop.yml',RULE),('am.yml',AM%key)]: (work/f).write_text(text)
    with zipfile.ZipFile(jar) as z:
        z.extractall(work/'classes',[x for x in z.namelist() if x.startswith(('BOOT-INF/classes/','BOOT-INF/lib/'))])
    dest=work/'classes/org/example/alert/IncidentLoopNoticeProbe.class'; dest.parent.mkdir(parents=True);dest.write_bytes(probe_class.read_bytes())
    docker('network','create',prefix)
    try:
        if vector:
            config=work/'embed.yaml'
            config.write_text('listen-client-urls: http://0.0.0.0:2379\nadvertise-client-urls: http://127.0.0.1:2379\nquota-backend-bytes: 4294967296\n')
            milvus=start('milvus','argus-uat-milvus:2.5.10',5120,'-v',f'{config}:/milvus/configs/embedEtcd.yaml:ro',
                         '-e','ETCD_USE_EMBED=true','-e','ETCD_DATA_DIR=/var/lib/milvus/etcd','-e','ETCD_CONFIG_PATH=/milvus/configs/embedEtcd.yaml',
                         '-e','COMMON_STORAGETYPE=local',cmd=('milvus','run','standalone'))
            start('cache','redis:7-alpine',128,cmd=('redis-server','--save','','--appendonly','no'))
            await_ready(lambda: docker('exec',milvus,'curl','--max-time','2','-fsS','http://127.0.0.1:9091/healthz'))
        db=start('fixture-db','postgres:16-alpine',320,'-e','POSTGRES_USER=fixture','-e','POSTGRES_DB=fixture','-e','POSTGRES_PASSWORD='+password)
        probe=start('signal','python:3.12-alpine',96,'-v',f'{work}/signal:/state:ro',cmd=('python','-c',EXPORTER))
        start('am','prom/alertmanager:v0.28.1',128,'-v',f'{work}/am.yml:/etc/alertmanager/alertmanager.yml:ro',
              cmd=('--config.file=/etc/alertmanager/alertmanager.yml','--cluster.listen-address='))
        start('prom','prom/prometheus:v3.5.0',256,'-v',f'{work}/prom.yml:/etc/prometheus/prometheus.yml:ro','-v',f'{work}/loop.yml:/etc/prometheus/loop.yml:ro')
        start('loki','grafana/loki:3.5.5',448,cmd=('-config.file=/etc/loki/local-config.yaml','-reporting.enabled=false'))
        await_ready(lambda: sql('select 1')=='1')
        props={'argus':{'assets':{'users':{'writer':dict(token=actor,writer=True,environments=['lab'],investigate=True)}},
           'metrics':{'instances':'loop-01'},'logging':{'instance':'loop-01','provider':'loki','loki':{'base-url':'http://loki:3100'}},
           'manuals':{'alert':{'bindings':[dict(job='seckill',instance='loop-01',environment='lab')]}},'observability':{'request-evidence':True}},
           'prometheus':{'base-url':'http://prom:9090'},'logging':{'pattern':{'level':'%5p'}}}
        settings=dict(RAG_RETRIEVAL_MODE='bm25',RAG_RETRIEVAL_BM25_DIR='/books',APP_API_KEY=key,ALERT_WEBHOOK_TOKEN=key,SPRING_APPLICATION_JSON=json.dumps(props),ALERTING_ENABLED='true',
              ALERT_ANALYSIS_ENABLED='true',ALERT_ANALYSIS_INCIDENT_RECALL='true',ALERT_ANALYSIS_MAX_ATTEMPTS='1',FEISHU_ENABLED='false',
              ALERT_DATABASE_URL='jdbc:postgresql://fixture-db:5432/fixture',ALERT_DATABASE_USERNAME='fixture',ALERT_DATABASE_PASSWORD=password,
              SESSION_STORE='memory',MANAGEMENT_HEALTH_REDIS_ENABLED='false',SPRING_AI_MCP_CLIENT_ENABLED='false',SPRING_MAIN_LAZY_INITIALIZATION='true')
        if vector:
            settings.update(RAG_RETRIEVAL_MODE='vector',MILVUS_URI='http://milvus:19530',MILVUS_COLLECTION_NAME='loop_fixture',
                            REDIS_HOST='cache',REDIS_PORT='6379',ARGUS_UPLOAD_VERSIONS_DIR='/tmp/versions',FILE_UPLOAD_PATH='/tmp/legacy')
        app=start('fixture-app','eclipse-temurin:17-jre',1050,'-v',f'{work}/books:/books:ro','-v',f'{jar}:/candidate.jar:ro','-e','DASHSCOPE_API_KEY',
                  *[v for k,val in settings.items() for v in ('-e',k+'='+val)],cmd=('java','-Xmx560m','-jar','/candidate.jar','--server.port=8080'))
        await_ready(lambda: api('/actuator/health').get('status')=='UP')
        for kind,ident,extra in [('HOST','host-1',{}),('SERVICE','seckill',{}),('DEPLOYMENT','app-1',dict(host='host-1',service='seckill',prometheus=dict(job='seckill',instance='loop-01')))]:
            api('/api/assets?env=lab&expected=0','PUT',dict(kind=kind,id=ident,name=ident,active=True,**extra))
        target=dict(environment='lab',service='seckill',deployment='app-1')
        asset=api('/api/ai_ops/investigate','POST',target)
        assert asset['target']==target and asset['samples']>0 and asset['status']=='OK',asset
        draft=api('/api/manuals/loop-book/versions?env=lab','POST',dict(title='LoopPending PENDING',markdown='LoopPending PENDING 核验连接等待数和本次日志异常。'))
        api(f'/api/manuals/loop-book/active?env=lab&expected=0&version={draft}','PUT')
        task=None
        if vector:
            task=docker('exec',probe,'python','-c',UPLOAD,key)
            def indexed():
                status=api('/api/index/tasks/'+task)['data']['status']
                assert status!='FAILED','index failed'
                return status=='SUCCESS'
            await_ready(indexed,120)
        notices('register')
        await_ready(lambda: docker('exec',probe,'python','-c',"import urllib.request as u;print(u.urlopen('http://loki:3100/ready').status)")=='200')
        events=[]
        for n in (1,2):
            line=dict(streams=[dict(stream=dict(job='seckill',service_name='seckill-app',instance='loop-01'),
                                    values=[[str(time.time_ns()),f'[loop-uat-{n}] TimeoutError: synthetic loop sample {n}']])])
            docker('exec',probe,'python','-c',"import urllib.request as u,sys;assert u.urlopen(u.Request('http://loki:3100/loki/api/v1/push',sys.argv[1].encode(),{'Content-Type':'application/json'})).status==204",json.dumps(line))
            signal(n); event=wait_event(n); events.append(event)
            link=api('/api/ai_ops/investigate','POST',dict(eventId=event['event']))
            assert link['target']==target and link['status']=='OK';event['asset']=link
            if n==1:
                change=dict(version=0,action='CONFIRM',actor='loop-fixture',reason='isolated API test',errorCode='TimeoutError',cause='HISTORICAL_ONLY',
                            appliesWhen='isolated sample',remedy='FIXTURE_REMEDY',verification='signal recovered')
                assert api('/api/incidents/'+event['event']+'/changes','POST',change)['data']['version']==1
                event['reviewVersion']=1
        assert events[0]['event']!=events[1]['event'] and events[0]['event']+' v1' in events[1]['report']
        assert '根因待验证' in events[1]['report'] and all(tag not in events[1]['report'] for tag in ('HISTORICAL_ONLY','FIXTURE_REMEDY'))
        assert sql('select count(*) from alert_events')=='2' and sql('select count(*) from feishu_outbox where sent_at is not null')=='6'
        return dict(retrieval=settings['RAG_RETRIEVAL_MODE'],indexTask=task,sha256=sha(jar),probeSha256=sha(probe_class),asset=asset,events=events,delivery='process-local recipient only',review='scripted HTTP CONFIRM',signal='synthetic samples')
    except Exception:
        for name in names:
            try:
                lines=docker('logs',name).splitlines()
                for line in [x for x in lines if 'agentloop ' in x or 'ERROR' in x or 'Caused by:' in x or 'level=error' in x][-20:]:
                    print(line.replace(key,'***').replace(password,'***').replace(actor,'***').replace(os.environ['DASHSCOPE_API_KEY'],'***')[:350],file=sys.stderr)
            except RuntimeError: pass
        raise
    finally:
        for name in [prefix+'-sink',*reversed(names)]:
            try: docker('rm','-f','-v',name)
            except RuntimeError: pass
        docker('network','rm',prefix)
        assert not docker('ps','-a','--filter','name='+prefix,'-q')

if __name__=='__main__':
    with tempfile.TemporaryDirectory() as temp:
        report=verify(pathlib.Path(sys.argv[1]).resolve(),pathlib.Path(sys.argv[2]),pathlib.Path(temp),'--vector' in sys.argv[3:])
    print(json.dumps(dict(report,cleaned=True),ensure_ascii=False))
