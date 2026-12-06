"""Reproduce from the repository root with Python 3.13:
    python eval/convergence_routes.py
    python eval/retrieval_convergence.py dev
    python eval/retrieval_convergence.py holdout

The saved route snapshot supports offline dev replay. Historical arms retain failed
questions in their denominators and their original retrieval timings. Prefix arms
reuse limit=100 remote timings plus local lexical/fusion work as applicable.
Reported cost is API calls and provider usage, without assumed prices. The context
estimate counts each non-ASCII character as one token and each ASCII character as
one quarter token with two newlines between chunks, rounding up once. It excludes
question, system prompt, generation and metadata. Budget is feasibility only.
Precision uses requested K (missing ranks score zero). Recall is macro per query.
Complete requires all distinct gold evidence units; span matching follows dev_paired.
For candidate rows K is the pool cap. For B, depth denotes per-route depth on each
of three queries, each first fusion capped at 30 and second fusion capped at 30.
Selection is restricted to measured tuples and weights each dev dataset equally.
Within two absolute points of best completeness minimize K, then depth, then
maximize completeness and minimize calls. Candidate-ceiling selection is separate.
"""
import csv, json, math, sys, time, hashlib
from collections import Counter, defaultdict
from functools import lru_cache
from concurrent.futures import ThreadPoolExecutor
import numpy as np
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt
import convergence_routes as c
from convergence_routes import d, ROOT, OUTPUT


def input_path(name):
    # Frozen manifests use logical filenames, including the saved route snapshot.
    return c.ROUTES if name == c.ROUTES.name else ROOT / name


def read(name):
    return [json.loads(line) for line in input_path(name).read_text(encoding='utf8').splitlines()]


def dump(name, obj):
    (OUTPUT/name).write_text(json.dumps(obj,indent=2,ensure_ascii=False),encoding='utf8')


def save(name,rows):
    with (OUTPUT/name).open('w',encoding='utf8') as f:
        for r in rows: f.write(json.dumps(r,ensure_ascii=False)+'\n')


@lru_cache(None)
def hits(gold, ref):
    x=d.docs[ref]; out=set()
    for g in gold:
        if '@' in g:
            src,ab=g.rsplit('@',1); a,b=map(int,ab.split('-')); match=src==x['source'] and min(b,int(x['end']))-max(a,int(x['start']))>=.3*(b-a)
        else: match=g==ref
        if match: out.add(g)
    return out


@lru_cache(None)
def units(ref):
    text=d.docs[ref]['content']; non=sum(ord(ch)>127 for ch in text)
    return 4*non+len(text)-non


def metric(ds,row,arm,depth,k,rank,ms,log,kind='final'):
    gold=tuple((row['gold_spans'] or row['gold_refs']).split(';')); rank=rank[:k]; h=[hits(gold,r) for r in rank]; covered=set().union(*h); ctx=math.ceil((sum(map(units,rank))+2*max(0,len(rank)-1))/4)
    return dict(dataset=ds,qid=row['qid'],arm=arm,depth=depth,k=k,kind=kind,returned=len(rank),complete=int(set(gold)==covered),recall=len(covered)/len(set(gold)),precision=sum(map(bool,h))/k,mrr=next((1/i for i,v in enumerate(h,1) if v),0),tokens=ctx,budget=int(ctx<=2500),ms=ms,calls=len(log),service_calls=dict(Counter(e['service'] for e in log)),usage=[(e['service'],e.get('usage')) for e in log],rank=rank)


def fusion(v,b,n):
    scores=Counter()
    for route in [v,b]:
        for i,ref in enumerate(route[:n],1): scores[ref]+=1/(60+i)
    return sorted(scores,key=scores.get,reverse=True)[:n]


def summary(rows):
    groups=defaultdict(list)
    for r in rows: groups[tuple(r[k] for k in ['dataset','arm','depth','k','kind'])].append(r)
    out=[]
    for key,rs in groups.items():
        g=dict(zip(['dataset','arm','depth','k','kind'],key)); g['n']=len(rs)
        for m in ['complete','recall','precision','mrr','tokens','budget','calls','returned']: g[m]=float(np.mean([r[m] for r in rs]))
        g['p50_ms'],g['p95_ms']=np.percentile([r['ms'] for r in rs],[50,95]).tolist(); totals=Counter(); missing=Counter(); usage=defaultdict(Counter)
        for r in rs:
            totals.update(r['service_calls'])
            for service,u in r['usage']:
                if not u: missing[service]+=1
                else: usage[service].update({k:v for k,v in u.items() if type(v)==int})
        g.update(service_calls=totals,reported_usage=usage,missing_usage=missing); out.append(g)
    return out


def means(groups):
    pairs=defaultdict(list)
    for g in groups: pairs[g['arm'],g['depth'],g['k'],g['kind']].append(g)
    assert all(len(gs)==2 for gs in pairs.values())
    return [dict(arm=a,depth=n,k=k,kind=t,**{m:np.mean([g[m] for g in gs]) for m in ['complete','recall','precision','mrr','tokens','budget','calls']}) for (a,n,k,t),gs in pairs.items()]


def plot(avg,pick,groups):
    fig,axs=plt.subplots(3,4,figsize=(18,11.8),layout='constrained'); axes=axs.ravel(); arms=['baseline','A+D','B','C','BM25','vector','RRF']
    for ax,m,title in zip(axes[:6],['complete','recall','precision','mrr','tokens','budget'],['All evidence retrieved','Evidence recall','Precision','Reciprocal rank','Mean context tokens','Within 2,500 tokens']):
        for a in arms:
            gs=sorted((g for g in avg if g['arm']==a and g['kind']=='final' and (a!='RRF' or g['depth']==30)),key=lambda g:g['k']); ax.plot([g['k'] for g in gs],[g[m] for g in gs],marker='.',label=a)
        ax.set(title=title,xlabel='Final K',xticks=[1,3,5,7,10]); ax.grid(alpha=.2)
    axes[4].axhline(2500,color='black',ls=':',lw=1); axes[0].legend(fontsize=8,ncol=2)
    for kind,k,ax,title in [('pool',None,axes[6],'Candidate ceiling'),('final',pick['k'],axes[7],f'Final RRF @ K={pick["k"]}')]:
        gs=sorted((g for g in avg if g['arm']=='RRF' and g['kind']==kind and (not k or g['k']==k)),key=lambda g:g['depth']);
        for m in ['complete','recall']: ax.plot([g['depth'] for g in gs],[g[m] for g in gs],'.-',label=m)
        ax.set(title=title,xlabel='Per-route depth = fused pool cap',xticks=c.DEPTHS); ax.legend(); ax.grid(alpha=.2)
    for ax,m,title in zip(axes[8:11],['p50_ms','p95_ms','calls'],['Median retrieval latency (ms)','P95 retrieval latency (ms)','Remote calls per question']):
        for i,ds in enumerate(c.SETS):
            vals=[next(g[m] for g in groups if g['dataset']==ds and g['arm']==a and g['kind']=='final' and g['k']==1 and (a!='RRF' or g['depth']==30)) for a in arms]; ax.bar(np.arange(len(arms))+.35*i,vals,.35,label=ds)
        ax.set_xticks(np.arange(len(arms))+.175,arms,rotation=35); ax.set_title(title); ax.legend(fontsize=8)
        if m!='calls': ax.set_yscale('log')
    ax=axes[11]; ax.set_title('Candidate ceiling by dataset');
    for ds in c.SETS:
        gs=sorted((g for g in groups if g['dataset']==ds and g['kind']=='pool'),key=lambda g:g['depth']); ax.plot(c.DEPTHS,[g['complete'] for g in gs],'.-',label=ds)
    ax.legend(); ax.grid(alpha=.2); ax.set_xlabel('Per-route depth = fused pool cap'); ax.set_xticks(c.DEPTHS)
    fig.suptitle('Retrieval convergence | equally weighted dev sets (117 + 54) | RRF at depth 30 in K panels'); fig.savefig(OUTPUT/'retrieval-convergence.png',dpi=180); plt.close(fig)


def dev():
    items={(ds,r['qid']):r for ds,r in c.questions('dev')}; data=[]; routes=read('convergence-routes.jsonl'); assert len(routes)==len(items)==171
    for ds,file in [('v3','dev_paired_full.jsonl'),('crossdoc','crossdoc_paired_full.jsonl')]:
        old=read(file); assert len({(r['qid'],r['arm']) for r in old})==len(old)==4*sum(s==ds for s,q in items)
        for r in old:
            row=items[ds,r['qid']]; assert r['query']==row['query']; data.extend(metric(ds,row,r['arm'],30,k,r['top10'],r['ms'],r['calls']) for k in range(1,11))
    for r in routes:
        ds=r['dataset']; row=items[ds,r['qid']]; v,b=r['vector'],r['bm25']; service_ms=sum(e['ms'] for e in r['calls']); bm_ms=r['bm25_ms']
        for a,rank,ms,log in [('vector',v,service_ms,r['calls']),('BM25',b,bm_ms,[])]: data.extend(metric(ds,row,a,100,k,rank,ms,log) for k in range(1,11))
        for n in c.DEPTHS:
            start=time.perf_counter(); pool=fusion(v,b,n); ms=service_ms+bm_ms+(time.perf_counter()-start)*1000
            data.append(metric(ds,row,'RRF',n,n,pool,ms,r['calls'],'pool')); data.extend(metric(ds,row,'RRF',n,k,pool,ms,r['calls']) for k in range(1,11))
    save('convergence-dev.jsonl',data); groups=summary(data); avg=means(groups); dump('convergence-dev-summary.json',dict(per_dataset=groups,equal_weight=avg)); final=[r for r in avg if r['kind']=='final']; best=max(g['complete'] for g in final); pick=min((g for g in final if g['complete']>=best-.020000000001),key=lambda g:(g['k'],g['depth'],-g['complete'],g['calls'],g['arm'])); pool=[r for r in avg if r['kind']=='pool']; maxpool=max(g['complete'] for g in pool); selected=min(g['depth'] for g in pool if g['complete']>=maxpool-.020000000001)
    frozen=dict(arm=pick['arm'],depth=pick['depth'],k=pick['k'],pool_workpoint=selected,best_dev=best,selected_dev=pick['complete'],route_fetch=100 if pick['arm'] in ['vector','BM25','RRF'] else 30,inputs={name:hashlib.sha256(input_path(name).read_bytes()).hexdigest() for name in ['chunks-full.csv',*c.SETS.values(),'dev_paired.py','dev_paired_full.jsonl','crossdoc_paired_full.jsonl','convergence-routes.jsonl']}); path=OUTPUT/'convergence-frozen.json'
    if path.exists(): assert json.loads(path.read_text())==frozen
    else: dump(path.name,frozen)
    plot(avg,pick,groups); print(frozen)


def holdout():
    if (OUTPUT/'convergence-holdout-summary.json').exists():
        print('Frozen holdout evaluation already complete'); return
    pick=json.loads((OUTPUT/'convergence-frozen.json').read_text());
    for name,expected in pick['inputs'].items():
        assert hashlib.sha256(input_path(name).read_bytes()).hexdigest()==expected, name
    arm=pick['arm']; n=pick['depth']; k=pick['k']; items=c.questions('holdout'); assert Counter(ds for ds,r in items)=={'v3':28,'crossdoc':18}
    def one(item):
        ds,row=item; q=row['query']; key=f"holdout/{ds}/{row['qid']}/{arm}/{n}/{k}"
        def run():
            if arm in d.ARMS:
                result=d.run(q,arm); return result
            start=time.perf_counter(); log=[]; v=[]; b=[]
            if arm!='BM25': v,log=c.acquire(q,100)
            if arm!='vector': b,_=c.lexical(q,100)
            rank=fusion(v,b,n) if arm=='RRF' else (b if arm=='BM25' else v)
            return dict(top10=rank[:k],ms=(time.perf_counter()-start)*1000,calls=log)
        raw=c.checkpoint(key,run); return dict(**metric(ds,row,arm,n,k,raw['top10'],raw['ms'],raw['calls']),error=raw.get('error'),degraded=raw.get('degraded',[]))
    with ThreadPoolExecutor(max_workers=4) as pool: data=list(pool.map(one,items))
    save('convergence-holdout.jsonl',data); groups=summary(data)
    for g in groups:
        p=g['complete']; size=g['n']; z=1.95996398454; den=1+z*z/size; mid=(p+z*z/(2*size))/den; delta=z*math.sqrt((p*(1-p)+z*z/(4*size))/size)/den; g['wilson95']=[mid-delta,mid+delta]; g['failed']=sum(bool(r['error']) for r in data if r['dataset']==g['dataset'])
    dump('convergence-holdout-summary.json',groups); print(groups)

if __name__=='__main__':
    c.setup(); d.init(); {'dev':dev,'holdout':holdout}[sys.argv[1]]()
