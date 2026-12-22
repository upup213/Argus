"""Use only in an isolated ws-<suffix> Compose test fixture, never the standing database.
lab.json is local-only [loopbackPort, apiKey, {alice, bob, admin}] with fixture tokens.
Requires matching authorized seckill, Redis, MySQL and RabbitMQ assets and direct links.
"""
if not __debug__: raise RuntimeError("Run without -O")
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
import concurrent.futures
assert name.startswith("ws-") and Path("lab.json").exists()
assert os.environ.get("ARGUS_ISOLATED_FIXTURE")=="true"
env="verified-51"
def asset(id):
    return req("assets?env="+env)[id]

def add(id,expected=0):
    a=dict(asset("deployment-seckill-01")["asset"],id=id,name=id,prometheus=None,loki=None)
    return req(f"assets?env={env}&expected={expected}",obj=a,method="PUT")

def ask(mode,session,text,actor="alice",decision=None,environment=env):
    trace=str(uuid.uuid4())
    h={"X-API-Key":key,"X-Asset-User":actor,"X-Asset-Token":users[actor],"X-Asset-Environment":environment,
       "X-Trace-Id":trace,"Content-Type":"application/json"}
    q=dict(question=text,id=session,includeSteps=True,decision=decision)
    with http.urlopen(http.Request(url+"/api/"+mode,json.dumps(q).encode(),h),timeout=60) as r:
        raw=r.read().decode()
    if mode=="chat_stream":
        frames=[json.loads(l[5:]) for l in raw.splitlines() if l.startswith("data:")]
        assert frames[-1]["type"]=="done"
        body={f["type"]:f.get("data") for f in frames}
        body["answer"]=body["content"]
    else:
        body=json.loads(raw)["data"]
        assert body["success"]
    if decision:assert not body.get("steps")
    print(mode,trace,body["answer"][:52],flush=True)
    return body

def rights(writer):
    r=next(x for x in req("assets/users","admin") if x["actor"]=="bob")["policy"]
    r["value"]["writer"]=writer
    req("assets/users/bob","admin",r,"PUT")

for mode in ["chat","chat_stream"]:
    sid=uuid.uuid4().hex
    id="old-"+sid[:8]
    rev=add(id)
    def preview(actor="alice"):
        card=ask(mode,sid,"停用部署 ID "+id+" 的资产登记",actor)["change"]
        assert card["impact"]["deployment"]==id and card["impact"]["remaining"]>=1
        assert card["impact"]["dependencies"] and asset(id)["asset"]["active"]
        return card["id"]
    def decide(nonce,action="CONFIRM",actor="alice",session=sid,environment=env):
        return ask(mode,session,"确认",actor,dict(id=nonce,action=action),environment)["answer"]
    n=preview()
    assert "找不到" in decide(n,actor="bob")
    assert "找不到" in decide(n,session=uuid.uuid4().hex)
    assert "授权" in decide(n,environment="other")
    assert "无效" in decide(n,"yes")
    assert "取消" in decide(n,"CANCEL")
    assert "未重复" in decide(n)
    n=preview()
    sql("update web_registry_disable set expires_at=now()-interval '1 minute' where id='%s'"%uuid.UUID(n))
    assert "过期" in decide(n)
    n=preview()
    assert "deployment-redis-01" in ask(mode,sid,"Redis 部署在哪？")["answer"]
    assert "变化" in decide(n)
    n=preview()
    rev=add(id,rev)
    assert "变化" in decide(n)
    n=preview("bob")
    rights(False)
    try:
        assert "权限" in decide(n,actor="bob")
    finally:
        rights(True)
    decide(n,"CANCEL","bob")
    n=preview()
    before=asset(id)["since"]
    with concurrent.futures.ThreadPoolExecutor(2) as pool:
        replies=list(pool.map(decide,[n,n]))
    assert sum("已停用" in t for t in replies)==1 and sum("未重复" in t for t in replies)==1
    assert not asset(id)["asset"]["active"]
    import urllib.parse
    assert req("assets?env="+env+"&at="+urllib.parse.quote(before,safe=""))[id]["asset"]["active"]
    assert not ask(mode,sid,"停用部署 ID "+id+" 的资产登记").get("change")
    assert all(d["deployment"]["id"]!=id for d in req("assets/resolve?env="+env+"&name="+urllib.parse.quote("秒杀系统"))["deployments"])
    assert sql("select count(*) from web_registry_disable w join asset_revision r on r.revision=w.applied_revision where w.id='%s' and w.actor=r.actor and w.decision='APPLIED' and w.preview_trace<>w.decision_trace and r.previous->>'active'='true' and r.body->>'active'='false'"%uuid.UUID(n))=="1"
    print(mode,"audit and concurrency PASS")
for id in ["ui-old-chat","ui-old-stream"]:
    old=req("assets?env="+env).get(id)
    add(id,old["revision"] if old else 0)
