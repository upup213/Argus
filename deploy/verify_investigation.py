"""Use only in an isolated ws-<suffix> Compose test fixture, never the standing database.
lab.json is local-only [loopbackPort, apiKey, {alice, bob, admin}] with fixture tokens.
Requires matching authorized seckill, Redis, MySQL and RabbitMQ assets and direct links.
"""
import json,subprocess as sp,os,secrets,time,sys,urllib.request as http,urllib.error,uuid,pathlib
from pathlib import Path
os.umask(0o077)
def run(*args,data=None):
 return sp.check_output(args,input=data,stderr=sp.DEVNULL,timeout=45).decode().strip()
def docker(*args,**kwargs):return run('docker',*args,**kwargs)
def sql(query,db=None):
 return docker('exec','-i',db or name+'-db','psql','-XAt','-v','ON_ERROR_STOP=1','-U','argus','-d','argus',data=query.encode())
if os.environ.get("ARGUS_ISOLATED_FIXTURE")!="true" or not Path.cwd().name.startswith("catalog."):
 raise RuntimeError("isolated fixture required")
name='ws-'+Path.cwd().name.split('.')[-1].lower()
port,key,users=json.loads(Path('lab.json').read_text())
url='http://127.0.0.1:'+port
assert name[3:].isalnum() and len(name)>8 and set(users)=={'admin','alice','bob'}
cfg=dict(x.split("=",1) for x in json.loads(docker("inspect",name))[0]["Config"]["Env"])
assert cfg["APP_API_KEY"]==key and cfg["ALERT_DATABASE_URL"]=="jdbc:postgresql://"+name+"-db:5432/argus"
assert cfg["FEISHU_ENABLED"]=="false" and cfg["ALERT_ANALYSIS_ENABLED"]=="false"
assert docker('port',name,'9900/tcp')=='127.0.0.1:'+port
def req(path,actor='alice',obj=None,method=None,expect=200):
 h={'X-API-Key':key,'X-Asset-User':actor,'X-Asset-Token':users[actor],'Content-Type':'application/json'}
 try:
  with http.urlopen(http.Request(url+'/api/'+path,None if obj is None else json.dumps(obj).encode(),h,method=method),timeout=45) as r:
   body=r.read().decode();code=r.status
 except urllib.error.HTTPError as e:code=e.code;body=''
 assert code==expect,(path,code,expect)
 return json.loads(body) if body else None
# Run from a dedicated ws-lab fixture in its private directory.
assert name.startswith("ws-") and Path('lab.json').exists()
env='verified-51'
import collections
traces=[]
def chat(text,mode="chat",session=None,reply=None,actor='alice',environment=env):
 q={'question':text,'id':session or uuid.uuid4().hex,'includeSteps':True}
 trace=str(uuid.uuid4())
 if reply:q['reply']=reply
 h={'X-API-Key':key,'X-Asset-User':actor,'X-Asset-Token':users[actor],'X-Asset-Environment':environment,'X-Trace-Id':trace,'Content-Type':'application/json'}
 with http.urlopen(http.Request(url+'/api/'+mode,json.dumps(q).encode(),h),timeout=90) as r:
  s=r.read().decode()
 if mode=='chat':
  data=json.loads(s)['data'];assert data['success']
 else:
  parts=[json.loads(l[5:]) for l in s.splitlines() if l.startswith('data:')]
  assert parts[-1]['type']=='done'
  data={x['type']:x.get('data') for x in parts}
  data.update(answer=data['content'],taskId=data.get('task') or data.get('ask',{}).get('taskId'))
  assert ('event:ask' in s)==('ask' in data)
 calls=dict(collections.Counter(x.split('@')[0] for x in data.get('steps',[])))
 traces.append((trace,calls))
 print(mode,trace,calls,data.get('taskId'),data.get('ask',{}).get('field'),flush=True)
 assert not any(x in str(data) for x in ['你认为根因','选择工具','请确认告警','解释指标','请判断'])
 data['calls']=calls
 return data
def live(d,logs=True):
 assert not d.get('ask') and '只读调查' in d['answer'] and 'samples=' in d['answer'],d['answer']
 for k in ['MODEL','PLANNER','EXECUTOR','PROMETHEUS']+(['LOKI'] if logs else []):assert d['calls'].get(k),k
def follow(mode="chat",actor="alice"):
 sid=uuid.uuid4().hex
 assert 'seckill-01' in chat("秒杀系统部署在哪？",mode,sid,actor=actor)['answer']
 return sid,chat("帮我查这次连接超时的原因",mode,sid,actor=actor)
def seed(link=False):
 sql("delete from incident_members where event_id in (select id from alert_events where fingerprint='rca-fixture');delete from alert_events where fingerprint='rca-fixture'")
 ids=[str(uuid.uuid4()) for _ in range(2)]
 for i,service in enumerate(['seckill','redis' if link else 'seckill']):
  labels=dict(environment=env,service='svc-real-'+service,instance=service+'-01',job=service)
  sql("insert into alert_events(id,event_key,fingerprint,alert_name,status,starts_at,first_received_at,last_received_at,labels,analysis_status) values('%s','%s','rca-fixture','%s','firing',now(),now(),now(),'%s','skipped')"%(ids[i],uuid.uuid4().hex,['ConnectionTimeout','RedisBlocked' if link else 'HttpError'][i],json.dumps(labels)))
 if link:sql("insert into incident_members(event_id,root_id) values('%s','%s')"%(ids[1],ids[0]))
 return ids
def respond(d,action,value=None):
 ask=d['ask']
 return dict({k:ask[k] for k in ('taskId','questionId','revision','environment')},action=action,value=value)
sql("delete from incident_members where event_id in (select id from alert_events where fingerprint='rca-fixture');delete from alert_events where fingerprint='rca-fixture'")
sid=uuid.uuid4().hex
d=chat("帮我查这次连接超时的原因",session=sid)
assert d['ask']['field']=='DEPLOYMENT' and len(d['ask']['options'])==4
x=chat('不确定',session=sid,reply=respond(d,'unsure'))
assert not x['calls'] and not x.get('ask') and "未猜测" in x["answer"]
sid=uuid.uuid4().hex
d=chat('帮我调查不存在测试网关服务连接失败的根因',session=sid)
assert not d['ask']['options']
x=chat('手动补充',session=sid,reply=respond(d,'supplement','deployment-redis-01'))
live(x,False)
assert "未配置可用日志绑定" in x['answer'] and x['taskId']==d['taskId']
print("no target, empty options, unsure, manual deployment, missing logs PASS")
sid,d=follow()

live(d)
sid,d=follow("chat_stream")
live(d)
d=chat("秒杀连接池满了怎么排查？")
assert not d.get("ask") and not d["calls"].get("PROMETHEUS")
d=chat("看它最近十分钟的状态",session=sid)
assert d["calls"].get("PROMETHEUS") and not d["calls"].get("LOKI")
ids=seed(True)
sid,d=follow()

live(d)
assert all(i in d['answer'] for i in ids) and "deployment-redis-01" in d['answer']
ids=seed()
sid,d=follow('chat_stream')

assert d['ask']['field']=='INCIDENT' and len(d['ask']['options'])==2
r=respond(d,'select',ids[0])
c=chat('选择事件',session=sid,reply=r)
live(c)
assert c['taskId']==d['taskId'] and ids[0] in c['answer'] and ids[1] not in c['answer']
print("PASS")
from concurrent.futures import ThreadPoolExecutor
ids=seed()
sid,d=follow()
r=respond(d,"select",ids[1])
for data in [chat("选",reply=r),chat("选",session=sid,reply=r,actor="bob"),chat("选",session=sid,reply=dict(r,revision=88)),chat("选",session=sid,reply=dict(r,value="unknown")),chat("选",session=sid,reply=r,environment="other")]:
 assert not data['calls'] and not data.get('ask') and not data.get('taskId')
print('scope, actor, session, version, option PASS')
with ThreadPoolExecutor(2) as pool:
 results=list(pool.map(lambda mode:chat("选",mode,sid,r),["chat","chat_stream"]))
assert sum(x['calls'].get('PLANNER',0)>0 for x in results)==1
live(next(x for x in results if x["calls"]))
print("duplicate PASS")
sid,d=follow(actor='bob')
def rights(flag):
 u=next(x for x in req('assets/users','admin') if x['actor']=='bob')['policy']
 u['value']['investigate']=flag
 req('assets/users/bob','admin',u,'PUT')
rights(False)
try:
 x=chat('选','chat_stream',sid,respond(d,'select',ids[0]),'bob')
 assert not x['calls'] and '权限' in x['answer']
finally:rights(True)
print('revoked PASS')
sql("update web_investigation_wait set expires_at=now()-interval '1 minute' where task_id='%s'"%d['taskId'])
x=chat('选','chat',sid,respond(d,'select',ids[0]),'bob')
assert not x['calls'] and '失效' in x['answer']
print('expired PASS')
sid,d=follow()
seed()
x=chat('选','chat',sid,respond(d,'select',ids[0]))
assert not x['calls'] and '变化' in x['answer']
print('changed PASS')
sid,d=follow("chat_stream")
x=chat('不确定','chat_stream',sid,respond(d,'unsure'))
live(x)
assert "未选择具体事件" in x['answer']
assert x['taskId']==d['taskId']
print("unsure PASS")

time.sleep(1)
records=sp.check_output(["docker","logs",name],stderr=sp.STDOUT,timeout=30).decode().splitlines()
for trace,calls in traces:
 lines=[line.split('argus_request_evidence trace_id=')[1] for line in records if "argus_request_evidence trace_id="+trace+" " in line]
 assert len(lines)==1 and "outcome=COMPLETE " in lines[0],trace
 fields=dict(t.split('=',1) for t in lines[0].split()[1:])
 for entry in ("MODEL","PLANNER","EXECUTOR","PROMETHEUS","LOKI"):
  assert int(fields[entry.lower()])==calls.get(entry,0),(trace,entry)
print("terminal evidence matches",len(traces),"requests PASS")
