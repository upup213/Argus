"""Apply only missing, verified dependencies. Never overwrite an existing binding."""
import json
from pathlib import Path
import urllib.request

if not __debug__:
    raise RuntimeError('Run with assertions enabled')

props=dict(line.split('=',1) for line in Path('/opt/argus/assets-51.properties').read_text().splitlines() if '=' in line)
headers={'X-Asset-User':'initializer','X-Asset-Token':props['argus.assets.users.initializer.token'],
         'Content-Type':'application/json'}
import subprocess
env=json.loads(subprocess.check_output(['docker','inspect','-f','{{json .Config.Env}}','argus-app-1']))
headers['X-API-Key']=dict(line.split('=',1) for line in env)['APP_API_KEY']


def call(path,body=None):
    request=urllib.request.Request('http://127.0.0.1:9900/api/assets'+path,
        None if body is None else json.dumps(body).encode(),headers,method='GET' if body is None else 'PUT')
    with urllib.request.urlopen(request,timeout=8) as response:
        return json.load(response)


path='?env=verified-51'
rows=call(path)
assert rows['host-service']['asset']['active']
app=rows['deployment-seckill-01']['asset']
assert app['active'] and app['host']=='host-service' and app['service']=='svc-real-seckill'
wanted=[]
for job,name in [('redis','Redis'),('mysql','MySQL'),('rabbitmq','RabbitMQ')]:
    service='svc-real-'+job
    wanted.extend([dict(kind='SERVICE',id=service,name=name,active=True),
        dict(kind='DEPLOYMENT',id='deployment-'+job+'-01',name=name+' 01',active=True,host='host-service',
             service=service,prometheus=dict(job=job,instance=job+'-01')),
        dict(kind='DEPENDENCY',id='seckill-to-'+job,name='秒杀依赖 '+name,active=True,
             service=app['service'],targetService=service)])


def matches(expected,actual):
    return all(matches(v,actual.get(k)) if isinstance(v,dict) else actual.get(k)==v for k,v in expected.items())


for row in wanted:
    if row['id'] in rows:
        assert matches(row,rows[row['id']]['asset'])
    for part in rows.values():
        other=part['asset']
        if row['id']==other['id'] or not other['active']:
            continue
        if row['kind']=='DEPLOYMENT' and other.get('prometheus'):
            assert not matches(row['prometheus'],other['prometheus'])
        if row['kind']=='DEPENDENCY' and other['kind']=='DEPENDENCY':
            assert (row['service'],row['targetService'])!=(other['service'],other['targetService'])
for row in wanted:
    if __name__ == '__main__' and row['id'] not in rows:
        call(path+'&expected=0',row)
        print('created',row['id'])
rows=call(path)
assert all(matches(row,rows[row['id']]['asset']) for row in wanted)
print('validated',len(wanted),'assets')
