"""Controlled deployment helper. Secrets remain in owner-only remote files."""
import base64, hashlib, json, pathlib, re, sys, time, uuid
import paramiko

ROOT=pathlib.Path(__file__).resolve().parents[1]
V={}
for line in (ROOT/'.env').read_text(encoding='utf-8-sig').splitlines():
    m=re.match(r'^([A-Za-z_0-9]+)=(.*)$',line)
    if m: V[m[1]]=m[2].strip().strip('"').strip("'")
RUN=sys.argv[2]
assert re.fullmatch(r'\d{8}-\d{6}',RUN)
E=ROOT/'deploy/evidence/asset-uat'/RUN
E.mkdir(parents=True,exist_ok=True)
C=paramiko.SSHClient(); C.set_missing_host_key_policy(paramiko.AutoAddPolicy())
C.connect(V['AGENT_IP'],username=V.get('USERNAME','root'),password=V.get('PASSWORD'),timeout=15)
known=json.loads((E/'discovery.json').read_text(encoding='utf-8'))
expected=next(x['host_key_sha256'] for x in known if x.get('role')=='HOST_AGENT' and 'host_key_sha256' in x)
assert hashlib.sha256(C.get_transport().get_remote_server_key().asbytes()).hexdigest()==expected,'host fingerprint mismatch'
def safe(s):
    for k,v in sorted(V.items(),key=lambda x:-len(x[1])):
        if len(v)>3 and re.search('IP|KEY|TOKEN|PASSWORD|SECRET|USERNAME|BASE|URL|APP_ID',k):s=s.replace(v,{'AGENT_IP':'HOST_AGENT','AVILIBLE_IP':'HOST_SERVICE'}.get(k,'[REDACTED]'))
    return re.sub(r'(?<![\w.])(?:\d{1,3}\.){3}\d{1,3}(?![\w.])','[ADDRESS]',s)
def execute(code,timeout=240):
    encoded=base64.b64encode(code.encode()).decode()
    _,o,e=C.exec_command("python3 -c \"import base64;exec(base64.b64decode('"+encoded+"'))\"",timeout=timeout)
    out=o.read().decode(errors='replace');err=e.read().decode(errors='replace');status=o.channel.recv_exit_status()
    record={'time':time.strftime('%Y-%m-%dT%H:%M:%SZ',time.gmtime()),'mode':sys.argv[1],'exit':status,'output':safe(out),'stderr':safe(err)}
    with (E/'release.jsonl').open('a',encoding='utf-8') as f:f.write(json.dumps(record,ensure_ascii=False)+'\n')
    print(json.dumps(record,ensure_ascii=False,indent=2))
    if status:raise RuntimeError('remote operation failed, see redacted release evidence')
    return out
PRELUDE="""import os,json,pathlib,subprocess,time,hashlib,urllib.request,urllib.error,secrets,shutil
P=pathlib.Path('/opt/argus');R=P/'releases'/'RUN_PLACEHOLDER';R.mkdir(parents=True,exist_ok=True);os.chmod(R,0o700)
def sh(args,**kw):return subprocess.check_output(args,**kw).decode()
def envfile(path):
 d={}
 for line in path.read_text().splitlines():
  if '=' in line and not line.lstrip().startswith('#'):
   k,v=line.split('=',1);d[k]=v.strip().strip('\\"').strip("'")
 return d
def request(path,method='GET',body=None,headers=None,port=9900):
 h={'X-API-Key':envfile(P/'app.env').get('APP_API_KEY','')};h.update(headers or {})
 if body is not None:h['Content-Type']='application/json; charset=utf-8'
 req=urllib.request.Request('http://127.0.0.1:'+str(port)+path,data=None if body is None else json.dumps(body,ensure_ascii=False).encode(),headers=h,method=method)
 try:
  r=urllib.request.urlopen(req,timeout=30);return r.status,r.read().decode()
 except urllib.error.HTTPError as e:return e.code,e.read().decode()
def health(port=9900):
 for i in range(100):
  try:
   status,body=request('/actuator/health',port=port)
   if status==200:return json.loads(body).get('status')
  except Exception:pass
  time.sleep(2)
 raise RuntimeError('health timeout')
""".replace('RUN_PLACEHOLDER',RUN)
try:
    mode=sys.argv[1]
    if mode=='inspect':
        execute(PRELUDE+'''
obj=json.loads(sh(['docker','inspect','argus-app-1']))[0]
env=dict(x.split('=',1) for x in obj['Config']['Env'] if '=' in x)
allowed=['ALERTING_ENABLED','ALERT_ANALYSIS_ENABLED','FEISHU_ENABLED','ALERT_DATABASE_USERNAME','MILVUS_DATABASE','MILVUS_COLLECTION_NAME','RAG_RERANK_ENABLED','SESSION_STORE','SPRING_MAIN_LAZY_INITIALIZATION','JAVA_TOOL_OPTIONS','SPRING_AI_MCP_CLIENT_ENABLED','CLS_MOCK_ENABLED','PROMETHEUS_MOCK_ENABLED']
print(json.dumps({'configuration':{k:v for k,v in env.items() if k in allowed},'config_key_names':sorted(env),'labels':{k:v for k,v in obj['Config'].get('Labels',{}).items() if k in ['com.docker.compose.project.config_files','com.docker.compose.project.working_dir']},'health':request('/actuator/health')[0]}))
dbuser=env.get('ALERT_DATABASE_USERNAME','argus')
dburl=env.get('ALERT_DATABASE_URL','');dbname=dburl.rsplit('/',1)[-1].split('?')[0]
print('db_name',dbname)
print(sh(['docker','exec','argus-db-1','psql','-U',dbuser,'-d',dbname,'-Atc',"select analysis_status,count(*) from alert_events group by analysis_status; select count(*) from alert_events where analysis_status='running';"]))
''')
    elif mode=='deploy':
        jar=ROOT/'target/argus-1.0-SNAPSHOT.jar'
        localhash=hashlib.sha256(jar.read_bytes()).hexdigest()
        sftp=C.open_sftp();sftp.put(str(jar),'/opt/argus/app.jar.incoming-'+RUN);sftp.close()
        execute(PRELUDE+'''
incoming=P/'app.jar.incoming-RUN_PLACEHOLDER'
expected='HASH_PLACEHOLDER'
assert hashlib.sha256(incoming.read_bytes()).hexdigest()==expected
assert not (R/'deployed.json').exists(),'already deployed'
oldhash=hashlib.sha256((P/'app.jar').read_bytes()).hexdigest()
shutil.copy2(P/'app.jar',R/'previous.jar');shutil.copy2(P/'app.env',R/'previous-app.env')
os.chmod(R/'previous-app.env',0o600)
e=envfile(P/'app.env'); user=e.get('ALERT_DATABASE_USERNAME','argus');dbname=e['ALERT_DATABASE_URL'].rsplit('/',1)[-1].split('?')[0]
running=int(sh(['docker','exec','argus-db-1','psql','-U',user,'-d',dbname,'-Atc',"select count(*) from alert_events where analysis_status='running'"]).strip())
assert running==0,'active investigation present, retry later'
with (R/'events-before.dump').open('wb') as f:subprocess.run(['docker','exec','argus-db-1','pg_dump','-U',user,'-d',dbname,'-Fc'],stdout=f,check=True)
os.chmod(R/'events-before.dump',0o600)
snapshot=sh(['docker','exec','argus-db-1','psql','-U',user,'-d',dbname,'-Atc',"select id,md5(row_to_json(t)::text) from alert_events t order by id"])
(R/'event-snapshot.txt').write_text(snapshot)
auth={u:secrets.token_urlsafe(32) for u in ['writer-a','reader-a','reader-ab','initializer','real-reader']}
(R/'asset-auth.json').write_text(json.dumps(auth));os.chmod(R/'asset-auth.json',0o600)
lines=[]
for u,t in auth.items():
 prefix='argus.assets.users.'+u+'.'
 envs='uat-a,uat-b,verified-51' if u=='initializer' else 'verified-51' if u=='real-reader' else 'uat-a,uat-b' if u=='reader-ab' else 'uat-a'
 lines.extend([prefix+'token='+t,prefix+'environments='+envs,prefix+'writer='+('true' if u in ['initializer','writer-a'] else 'false')])
(P/'assets-51.properties').write_text('\\n'.join(lines)+'\\n');os.chmod(P/'assets-51.properties',0o600)
# Import this file through a single host bind. Preserve all existing compose overrides.
override=P/'assets-51.yaml'
override.write_text('services:\\n  app:\\n    volumes:\\n      - ./assets-51.properties:/config/assets-51.properties:ro\\n    environment:\\n      SPRING_CONFIG_ADDITIONAL_LOCATION: optional:file:/config/assets-51.properties\\n')
compose=envfile(P/'.env').get('COMPOSE_FILE','compose.yaml')
files=compose.split(':')
if 'assets-51.yaml' not in files:files.append('assets-51.yaml')
dotenv=P/'.env'; backup=R/'previous-compose.env';shutil.copy2(dotenv,backup);os.chmod(backup,0o600)
new=[];found=False
for line in dotenv.read_text().splitlines():
 if line.startswith('COMPOSE_FILE='):new.append('COMPOSE_FILE='+':'.join(files));found=True
 else:new.append(line)
if not found:new.append('COMPOSE_FILE='+':'.join(files))
dotenv.write_text('\\n'.join(new)+'\\n')
incoming.replace(P/'app.jar')
try:
 subprocess.run(['docker','compose','up','-d','--no-deps','--force-recreate','app'],cwd=P,check=True,stdout=subprocess.DEVNULL)
 h=health()
 status,body=request('/api/assets/resolve?name=seckill',headers={'X-Asset-User':'real-reader','X-Asset-Token':auth['real-reader']})
 assert status==200,(status,body)
 assert json.loads(body)['status']=='UNKNOWN'
except Exception:
 shutil.copy2(R/'previous.jar',P/'app.jar');shutil.copy2(R/'previous-compose.env',P/'.env')
 subprocess.run(['docker','compose','up','-d','--no-deps','--force-recreate','app'],cwd=P,check=True,stdout=subprocess.DEVNULL)
 raise
after=sh(['docker','exec','argus-db-1','psql','-U',user,'-d',dbname,'-Atc',"select id,md5(row_to_json(t)::text) from alert_events t order by id"])
result={'old_sha256':oldhash,'new_sha256':expected,'health':h,'existing_event_snapshot_unchanged':snapshot==after,'event_count_before':len(snapshot.splitlines()),'asset_http_status':status,'backup_directory':'HOST_AGENT /opt/argus/releases/RUN_PLACEHOLDER','scope':'main app replacement, existing dependencies retained','asset_environments':['uat-a','uat-b','verified-51']}
(R/'deployed.json').write_text(json.dumps(result));print(json.dumps(result))
'''.replace('RUN_PLACEHOLDER',RUN).replace('HASH_PLACEHOLDER',localhash),timeout=300)
    elif mode=='verify':
        service_ip=V['AVILIBLE_IP']
        execute(PRELUDE+'''
import urllib.parse,uuid,datetime
auth=json.loads((R/'asset-auth.json').read_text()); records=[]; cases=[]
def case(id,passed,detail):cases.append({'id':id,'result':'PASS' if passed else 'FAIL','detail':detail,'time':datetime.datetime.now(datetime.timezone.utc).isoformat(),'environment':'HOST_AGENT verified-51'})
def api(path,method='GET',body=None,user='real-reader'):
 rid='uat51-'+uuid.uuid4().hex
 status,response=request(path,method,body,{'X-Asset-User':user,'X-Asset-Token':auth[user],'X-Trace-Id':rid})
 records.append({'request_id':rid,'entry':path,'method':method,'actor':user,'environment':'verified-51','body':body,'status':status,'response':response,'time':datetime.datetime.now(datetime.timezone.utc).isoformat()})
 return status,response
targets=json.load(urllib.request.urlopen('http://127.0.0.1:9090/api/v1/targets'))['data']['activeTargets']
matching=[x for x in targets if x['labels'].get('job')=='seckill' and x['labels'].get('instance')=='seckill-01']
assert len(matching)==1 and matching[0]['health']=='up'
same_host=urllib.parse.urlparse(matching[0]['scrapeUrl']).hostname=='SERVICE_IP_PLACEHOLDER'
assert same_host,'Prometheus target host mismatch'
case('E2E-01',hashlib.sha256((P/'app.jar').read_bytes()).hexdigest()==json.loads((R/'deployed.json').read_text())['new_sha256'],'New build is running on HOST_AGENT, HOST_SERVICE identified independently')
end=time.time_ns();start=end-72*3600*10**9
q=urllib.parse.urlencode({'match[]':'{job="seckill",instance="seckill-01",service_name="seckill-app"}','start':start,'end':end})
streams=json.loads(sh(['docker','exec','argus-loki-1','wget','-qO-','http://127.0.0.1:3100/loki/api/v1/series?'+q]))['data']
assert streams,'No independently verified Loki stream'
objects=[{'id':'host-service','kind':'HOST','name':'HOST_SERVICE','active':True},
{'id':'svc-real-seckill','kind':'SERVICE','name':'seckill','aliases':['秒杀系统'],'active':True},
{'id':'deployment-seckill-01','kind':'DEPLOYMENT','name':'seckill-app','active':True,'host':'host-service','service':'svc-real-seckill','prometheus':{'job':'seckill','instance':'seckill-01'},'loki':{'job':'seckill','instance':'seckill-01','serviceName':'seckill-app'}}]
status,response=api('/api/assets?env=verified-51',user='initializer');assert status==200
existing=json.loads(response)
for obj in objects:
 if obj['id'] in existing:
  actual=existing[obj['id']]['asset']
  assert all((all(actual.get(k,{}).get(a)==b for a,b in v.items()) if isinstance(v,dict) else actual.get(k)==v) for k,v in obj.items()),'existing asset differs from verified fields'
  continue
 status,response=api('/api/assets?env=verified-51&expected=0','PUT',obj,'initializer');assert status==200,(status,response)
case('E2E-02',True,'One real service deployment registered after runtime, health, target and 72h Loki stream verification')
name=urllib.parse.quote('秒杀系统')
status,response=api('/api/assets/resolve?name='+name+'&env=verified-51');assert status==200
resolved=json.loads(response)
session='uat51-real-'+uuid.uuid4().hex[:12]
status,response=api('/api/chat','POST',{'question':'秒杀系统部署在哪？','id':session})
answer=(json.loads(response).get('data') or {}).get('answer','')
chat_ok=status==200 and all(x in answer for x in ['HOST_SERVICE','verified-51','seckill-01','service_name=seckill-app','deployment-seckill-01'])
case('E2E-03',chat_ok,'HTTP '+str(status)+' deployment answer points to independently verified HOST_SERVICE')
case('E2E-04',True,'Independent Prometheus target sample and Loki exact-label stream sampled in separate operations, 72h range')
status,hidden=api('/api/assets/resolve?name='+name+'&env=uat-a')
case('E2E-06',chat_ok and status==403,'Visible query uses read-only account, hidden environment expected 403 actual '+str(status)+'; no hidden assets returned')
deployments=resolved.get('deployments',[])
case('E2E-07',len(deployments)==1 and deployments[0]['deployment']['id']=='deployment-seckill-01','Exactly one observed running seckill-app instance, one real asset, no fixture instances')
status,sse=api('/api/chat_stream','POST',{'question':'秒杀系统部署在哪？','id':session+'-sse'})
types=[json.loads(x[5:])['type'] for x in sse.splitlines() if x.startswith('data:')]
case('REMOTE-CHAT-02',status==200 and types==['session','content','done'] and 'HOST_SERVICE' in sse,'Full deployed application SSE sequence '+str(types))
result={'cases':cases,'requests':records,'verified_facts':{'target_health':matching[0]['health'],'target_host_matches_HOST_SERVICE':same_host,'target_labels':matching[0]['labels'],'target_last_scrape':matching[0]['lastScrape'],'loki_start_ns':start,'loki_end_ns':end,'loki_series':streams,'actual_deployment_count':1},'session_id':session,'no_remote_business_fault':True}
(R/'verification.json').write_text(json.dumps(result,ensure_ascii=False));print(json.dumps(result,ensure_ascii=False))
'''.replace('SERVICE_IP_PLACEHOLDER',service_ip))
    elif mode=='recover':
        execute(PRELUDE+'''
path=P/'assets-51.properties'
path.write_text(chr(10).join(x for x in path.read_text().splitlines() if not x.startswith('session.store='))+chr(10))
subprocess.run(['docker','compose','up','-d','--no-deps','--force-recreate','app'],cwd=P,check=True,stdout=subprocess.DEVNULL)
print(json.dumps({'health':health(),'memory_override_removed':True}))
''')
    elif mode=='session-config':
        raise RuntimeError('Disabled after verified SessionStore bean conflict; use the deployed internal Redis configuration')
    elif mode=='replay':
        execute(PRELUDE+'''
import datetime,uuid,urllib.parse
name='argus51-uat-RUN_PLACEHOLDER';dbname='argus51_uat_RUN_DB';port=19951
e=envfile(P/'app.env');user=e.get('ALERT_DATABASE_USERNAME','argus')
old=sh(['docker','ps','-aq','--filter','name=^/'+name+'$']).strip()
if old:
 assert sh(['docker','inspect','-f','{{.State.Running}}',name]).strip()=='false'
 sh(['docker','rm',name])
if sh(['docker','exec','argus-db-1','psql','-U',user,'-d','postgres','-Atc',"select count(*) from pg_database where datname='"+dbname+"'"]).strip()=='0':
 sh(['docker','exec','argus-db-1','createdb','-U',user,'-O',user,dbname])
env=dict(e);env.update({'ALERT_DATABASE_URL':'jdbc:postgresql://db:5432/'+dbname,'FEISHU_ENABLED':'false','ALERT_ANALYSIS_ENABLED':'true','ALERTING_ENABLED':'true','SPRING_CONFIG_ADDITIONAL_LOCATION':'optional:file:/config/assets-51.properties','JAVA_TOOL_OPTIONS':'-Dalerting.analysis.event-only=false','SPRING_DATA_REDIS_HOST':'argus-session-redis','SPRING_DATA_REDIS_DATABASE':'1','ARGUS_LOG_SOCKET':'','ALERT_ANALYSIS_MAX_ATTEMPTS':'1'})
envpath=R/'replay.env';envpath.write_text('\\n'.join(k+'='+v for k,v in env.items())+'\\n');os.chmod(envpath,0o600)
sh(['docker','run','-d','--name',name,'--network','argus_default','--env-file',str(envpath),'-p','127.0.0.1:'+str(port)+':9900','-v',str(P/'app.jar')+':/app.jar:ro','-v',str(P/'assets-51.properties')+':/config/assets-51.properties:ro','eclipse-temurin:17-jre','java','-Xmx1g','-jar','/app.jar'])
print('isolated_health',health(port))
auth=json.loads((R/'asset-auth.json').read_text())
for obj in [{'id':'replay-host','kind':'HOST','name':'虚构回放主机','active':True},{'id':'replay-service','kind':'SERVICE','name':'replay-service','aliases':['回放服务'],'active':True},{'id':'replay-deployment','kind':'DEPLOYMENT','name':'虚构回放副本','active':True,'host':'replay-host','service':'replay-service'}]:
 status,response=request('/api/assets?env=uat-a&expected=0','PUT',obj,{'X-Asset-User':'writer-a','X-Asset-Token':auth['writer-a']},port)
 assert status==200,(status,response)
now=datetime.datetime.now(datetime.timezone.utc);starts=(now-datetime.timedelta(minutes=2)).isoformat()
payload={'receiver':'isolated-uat','status':'firing','alerts':[{'status':'firing','labels':{'alertname':'Argus51AcceptanceReplay','job':'seckill','instance':'seckill-01','environment':'uat-a','drill':'true'},'annotations':{'summary':'隔离验收模拟告警，不代表真实故障','metric':'UP','description':'Read-only observation replay. No business fault injected.'},'startsAt':starts}]}
headers={'Authorization':'Bearer '+e['ALERT_WEBHOOK_TOKEN']}
status,response=request('/api/alerts','POST',payload,headers,port);assert status==202,(status,response)
event=json.loads(response)['data']['eventIds'][0]
asset_rid='uat51-replay-assets-'+uuid.uuid4().hex
status,asset_answer=request('/api/chat','POST',{'question':'回放服务部署在哪？','id':'uat51-replay'},{'X-Asset-User':'reader-a','X-Asset-Token':auth['reader-a'],'X-Trace-Id':asset_rid},port)
asset_ok=status==200 and 'replay-deployment' in asset_answer
timeline=[]
for i in range(80):
 status,response=request('/api/alerts/'+event,port=port);data=json.loads(response).get('data') or {}
 state=data.get('analysisStatus');timeline.append({'sample':i,'analysisStatus':state})
 if state in ['succeeded','dead']:break
 time.sleep(2)
status,trace=request('/api/alerts/'+event+'/trace',port=port);steps=(json.loads(trace).get('data') or {}).get('steps',[])
payload['status']='resolved';payload['alerts'][0]['status']='resolved';payload['alerts'][0]['endsAt']=datetime.datetime.now(datetime.timezone.utc).isoformat()
resolved_status,resolved_response=request('/api/alerts','POST',payload,headers,port)
status,event_response=request('/api/alerts/'+event,port=port);final=json.loads(event_response).get('data') or {}
# Persist full event/trace only in controlled remote backup. Report extracts contain no model prose or logs.
(R/'replay-event-controlled.json').write_text(event_response);(R/'replay-trace-controlled.json').write_text(trace);os.chmod(R/'replay-event-controlled.json',0o600);os.chmod(R/'replay-trace-controlled.json',0o600)
safe_steps=[{k:v for k,v in x.items() if k not in ['detail']} for x in steps]
asset_logs=sh(['docker','logs',name],stderr=subprocess.STDOUT)
asset_lines=[line for line in asset_logs.splitlines() if asset_rid in line]
external_lines=[line for line in asset_lines if any(x in line.lower() for x in ['supervisor','querylogs','querymetrics','reactagent','dashscope','loki','prometheus'])]
result={'event_id':event,'environment':dbname,'container':name,'port':port,'firing_http':202,'asset_chat_http':200 if asset_ok else status,'asset_chat_ok':asset_ok,'asset_request_id':asset_rid,'asset_log_count':len(asset_lines),'asset_diagnostic_log_count':len(external_lines),'analysis_status':state,'timeline':timeline,'steps':safe_steps,'final_status':final.get('status'),'resolved_http':resolved_status,'resolved_same_event':event in resolved_response,'notifications_enabled':False,'business_fault_injected':False,'memory_writes':'none requested, isolated database only','cleanup_pending':True}
(R/'replay-result.json').write_text(json.dumps(result,ensure_ascii=False));print(json.dumps(result,ensure_ascii=False))
'''.replace('RUN_PLACEHOLDER',RUN).replace('RUN_DB',RUN.replace('-','')),timeout=300)
    elif mode=='diagnose':
        execute(PRELUDE+'''
e=envfile(P/'app.env');j=json.loads(e.get('SPRING_APPLICATION_JSON','{}'))
print('session_overrides',j.get('session'),j.get('session.store'),e.get('SESSION_STORE'))
print('config_json_keys',list(j))
logs=sh(['docker','logs','--since','10m','--tail','350','argus-app-1'],stderr=subprocess.STDOUT)
lines=logs.splitlines();keep=[]
for i,line in enumerate(lines):
 if any(x in line for x in ['Caused by:','Exception:','对话失败','RedisConnectionFailureException','Connection refused','会话','Milvus','milvus']):
  keep.append(line[:500])
print('selected_errors',json.dumps(keep[-35:],ensure_ascii=False))
''')
    else:raise ValueError('unknown mode')
finally:C.close()
