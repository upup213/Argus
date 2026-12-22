"""Collect one deep route pair per dev query. SQLite checkpoints are per remote call."""
import hashlib
import json
import sqlite3
import time
from concurrent.futures import ThreadPoolExecutor
import numpy as np
import dev_paired as d

ROOT = d.ROOT
OUTPUT = ROOT / 'convergence'
ROUTES = OUTPUT / 'convergence-routes.jsonl'
DB = OUTPUT / 'convergence-checkpoints.sqlite'
SETS = {'v3': 'gold-set-v3.csv', 'crossdoc': 'gold-set-crossdoc-v1.csv'}
DEPTHS = [10,20,30,50,80,100]


def questions(split):
    return [(ds, r) for ds, file in SETS.items() for r in d.rows(file)
            if r['split'] == split and r['should_refuse'] == '0']


def setup():
    OUTPUT.mkdir(exist_ok=True)
    with sqlite3.connect(DB) as conn:
        conn.execute('create table if not exists cache (key text primary key, value text)')


def checkpoint(key, operation):
    with sqlite3.connect(DB, timeout=60) as conn:
        row = conn.execute('select value from cache where key=?',(key,)).fetchone()
        if row:
            if not row[0]: raise RuntimeError('uncertain remote attempt: '+key)
            return json.loads(row[0])
        conn.execute('insert into cache values (?,null)',(key,)); conn.commit()
        value = operation()
        conn.execute('update cache set value=? where key=?',(json.dumps(value,ensure_ascii=False), key)); conn.commit()
        return value


def acquire(q, depth):
    prefix = hashlib.sha256(q.encode()).hexdigest()
    def embed():
        log=[]
        vec=d.post(log,'embedding',d.API+'/compatible-mode/v1/embeddings',{'model':'text-embedding-v4','input':q,'dimensions':1024})['data'][0]['embedding']
        return vec,log
    vec,log=checkpoint(prefix+'/embedding',embed)
    def vector():
        events=[]
        hits=d.post(events,'milvus',d.ENV['MILVUS_URI'].rstrip('/')+'/v2/vectordb/entities/search',{'dbName':d.ENV['MILVUS_DATABASE'],'collectionName':'argus_eval','annsField':'vector','data':[vec],'limit':depth,'outputFields':['metadata'],'searchParams':{'metricType':'COSINE','params':{'nprobe':16}}})['data']
        ranks=[]
        for hit in hits:
            m=hit['metadata']; m=json.loads(m) if isinstance(m,str) else m
            k=f"{m['_file_name']}#{m['chunkIndex']}"; assert k in d.docs; ranks.append(k)
        return list(dict.fromkeys(ranks)),events
    ranks, events=checkpoint(prefix+'/vector/'+str(depth),vector)
    return ranks,log+events


def lexical(q,depth):
    start=time.perf_counter(); ids=[d.vocab[t] for t in d.tokens(q) if t in d.vocab]
    scores=np.asarray(d.bm[:,ids].sum(axis=1)).ravel()
    rank=[d.refs[i] for i in np.argsort(-scores,kind='stable')[:depth] if scores[i]>0]
    return rank,(time.perf_counter()-start)*1000


def routes(item):
    ds,r=item; q=r['query']; v,log=acquire(q,100); b,ms=lexical(q,100)
    return dict(dataset=ds,qid=r['qid'],vector=v,bm25=b,calls=log,bm25_ms=ms)

if __name__=='__main__':
    if ROUTES.exists():
        print('Using completed route snapshot'); raise SystemExit(0)
    setup(); d.init(); items=questions('dev'); first=routes(items[0]); print('first route collected',flush=True)
    with ThreadPoolExecutor(max_workers=6) as pool:
        allrows=[first,*pool.map(routes,items[1:])]
    ROUTES.write_text(''.join(json.dumps(r,ensure_ascii=False)+'\n' for r in allrows),encoding='utf8')
