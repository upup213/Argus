"""Read-only deployment discovery. Persist only redacted output."""
import json, os, re, sys, pathlib, hashlib, base64
import paramiko

root = pathlib.Path(__file__).resolve().parents[1]
values = {}
for line in (root / '.env').read_text(encoding='utf-8-sig').splitlines():
    m = re.match(r'^([A-Za-z_0-9]+)=(.*)$', line)
    if m:
        values[m[1]] = m[2].strip().strip('"').strip("'")
out = pathlib.Path(sys.argv[1])
out.mkdir(parents=True, exist_ok=True)
def redact(s):
    for k, v in sorted(values.items(), key=lambda p: -len(p[1])):
        if v and len(v) > 3 and re.search(r'IP|KEY|TOKEN|PASSWORD|SECRET|USERNAME|BASE|URL|APP_ID',k):
            s = s.replace(v, {'AGENT_IP':'HOST_AGENT','AVILIBLE_IP':'HOST_SERVICE'}.get(k, '[REDACTED]'))
    s = re.sub(r'(?<![\w.])(?:\d{1,3}\.){3}\d{1,3}(?![\w.])', '[ADDRESS]', s)
    return s
commands = {
    'runtime': "date -u '+%Y-%m-%dT%H:%M:%SZ'; java -version 2>&1 | head -3; docker ps --format '{{.Names}}|{{.Image}}|{{.Status}}|{{.Ports}}'",
    'artifacts': "find /opt /app /root -maxdepth 3 -type f -name '*argus*.jar' -exec sha256sum {} \\; 2>/dev/null | head -10",
    'process_roles': "ps -eo comm= | sort | uniq -c | grep -E 'java|postgres|prometheus|loki|docker|alloy'",
    'mounts': "docker ps --format '{{.Names}}' | while read n; do docker inspect --format '{{.Name}} {{range .Mounts}}{{.Destination}}={{.Source}} {{end}}' \"$n\"; done",
}
def remote_python(code):
    encoded=base64.b64encode(code.encode()).decode()
    return "python3 -c \"import base64;exec(base64.b64decode('"+encoded+"'))\""
result = []
for key, role in [('AGENT_IP','HOST_AGENT'),('AVILIBLE_IP','HOST_SERVICE')]:
    host = values.get(key)
    if not host:
        result.append({'role':role,'status':'BLOCKED','reason':'connection variable missing'})
        continue
    client = paramiko.SSHClient()
    client.load_system_host_keys()
    known = pathlib.Path.home()/'.ssh'/'known_hosts'
    if known.exists():
        client.load_host_keys(str(known))
    # Accept a first-seen host key for these explicitly configured hosts.
    # Existing conflicting keys still fail authentication.
    client.set_missing_host_key_policy(paramiko.AutoAddPolicy())
    try:
        client.connect(host, username=values.get('USERNAME','root'), password=values.get('PASSWORD'), timeout=12, auth_timeout=12, banner_timeout=12)
        result.append({'role':role,'host_key_sha256':hashlib.sha256(client.get_transport().get_remote_server_key().asbytes()).hexdigest()})
        for label, cmd in commands.items():
            _, stdout, stderr = client.exec_command(cmd, timeout=25)
            data = stdout.read().decode('utf-8',errors='replace') + stderr.read().decode('utf-8',errors='replace')
            result.append({'role':role,'check':label,'exit':stdout.channel.recv_exit_status(),'output':redact(data)})
        extra = {
          'HOST_AGENT': {
            'app_version': "docker exec argus-app-1 sh -c 'java -version 2>&1 | head -3; sha256sum /app.jar'; docker exec argus-db-1 postgres --version; python3 -c 'import zipfile; z=zipfile.ZipFile(\"/opt/argus/app.jar\"); print(\"asset_class_entries=\",[n for n in z.namelist() if n.startswith(\"BOOT-INF/classes/org/example/asset/\")])'",
            'prometheus_targets': "curl -fsS --max-time 10 http://127.0.0.1:9090/api/v1/targets | python3 -c 'import json,sys; d=json.load(sys.stdin); print(json.dumps([{\"labels\":x[\"labels\"],\"health\":x[\"health\"],\"lastScrape\":x[\"lastScrape\"]} for x in d[\"data\"][\"activeTargets\"]]))'",
            'prometheus_sample': "curl -fsSG --max-time 10 http://127.0.0.1:9090/api/v1/query --data-urlencode 'query=up{job=\"seckill\"}'",
            'loki_streams': "docker exec argus-loki-1 wget -qO- 'http://127.0.0.1:3100/loki/api/v1/series?match%5B%5D=%7Bjob%3D%22seckill%22%7D'",
            'asset_route': "curl -sS --max-time 10 -o /dev/null -w '%{http_code}' 'http://127.0.0.1:9900/api/assets/resolve?name=seckill'",
            'authenticated_asset_route': remote_python('''import json,subprocess,urllib.request,urllib.error
env=dict(x.split('=',1) for x in json.loads(subprocess.check_output(['docker','inspect','argus-app-1']))[0]['Config']['Env'] if '=' in x)
print('config_flags', {k:v for k,v in env.items() if k in ['ALERTING_ENABLED','ALERT_ANALYSIS_ENABLED','FEISHU_ENABLED','ALERT_ANALYSIS_EVENT_ONLY']})
print('asset_config_keys', [k for k in env if 'ASSET' in k])
key=env.get('APP_API_KEY',env.get('SECURITY_API_KEY',''))
if not key: print('BLOCKED app API key not in container environment')
else:
 req=urllib.request.Request('http://127.0.0.1:9900/api/assets/resolve?name=seckill',headers={'X-API-Key':key})
 try:
  r=urllib.request.urlopen(req,timeout=10);print('status',r.status,'body',r.read().decode())
 except urllib.error.HTTPError as e: print('status',e.code,'body',e.read().decode())
'''),
            'legacy_event_schema': remote_python('''import zipfile,hashlib,base64,json
z=zipfile.ZipFile('/opt/argus/app.jar')
path='BOOT-INF/classes/db/alert-events-schema.sql'
data=z.read(path)
print(json.dumps({'source':'HOST_AGENT deployed app.jar','entry':path,'sha256':hashlib.sha256(data).hexdigest(),'base64':base64.b64encode(data).decode()}))
'''),
            'loki_72h': remote_python('''import subprocess,time,json,urllib.parse
end=time.time_ns(); start=end-72*3600*10**9
q=urllib.parse.urlencode({'match[]':'{job="seckill",instance="seckill-01",service_name="seckill-app"}','start':start,'end':end})
raw=subprocess.check_output(['docker','exec','argus-loki-1','wget','-qO-','http://127.0.0.1:3100/loki/api/v1/series?'+q])
print(json.dumps({'start_ns':start,'end_ns':end,'series':json.loads(raw)}))
q=urllib.parse.urlencode({'query':'{job="seckill",instance="seckill-01",service_name="seckill-app"}','start':start,'end':end,'limit':1})
raw=subprocess.check_output(['docker','exec','argus-loki-1','wget','-qO-','http://127.0.0.1:3100/loki/api/v1/query_range?'+q])
d=json.loads(raw)
print(json.dumps({'status':d.get('status'),'streams':[{'labels':x['stream'],'timestamps':[v[0] for v in x['values']],'count':len(x['values'])} for x in d.get('data',{}).get('result',[])]}))
'''),
          },
          'HOST_SERVICE': {
            'business_health': "curl -fsS --max-time 10 http://127.0.0.1:8080/actuator/health",
            'business_image': "docker inspect --format '{{.Name}} image={{.Image}} started={{.State.StartedAt}} health={{.State.Health.Status}}' seckill-app; docker exec seckill-app sh -c 'find /app -maxdepth 2 -name \"*.jar\" -exec sha256sum {} \\;'",
          }
        }
        for label, cmd in extra[role].items():
            _, stdout, stderr = client.exec_command(cmd, timeout=25)
            data = stdout.read().decode('utf-8',errors='replace') + stderr.read().decode('utf-8',errors='replace')
            result.append({'role':role,'check':label,'exit':stdout.channel.recv_exit_status(),'output':redact(data)})
    except Exception as e:
        result.append({'role':role,'status':'BLOCKED','reason':redact(type(e).__name__+': '+str(e))})
    finally:
        client.close()
(out/'discovery.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
print(json.dumps(result,ensure_ascii=False,indent=2))
