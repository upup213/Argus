import json
import re
from collections import Counter, defaultdict
from statistics import mean
from adaptive_eval import OUT, load, save, d


def score(row, refs):
    gold=(row['gold_spans'] or row['gold_refs']).split(';'); covered=set(); hits=[]
    for ref in refs[:8]:
        x=d.docs[ref]; matches=set()
        for g in gold:
            m=re.fullmatch(r'(.*)@(\d+)-(\d+)',g)
            if m:
                src,a,b=m.groups(); a,b=int(a),int(b)
                if src==x['source'] and min(b,int(x['end']))-max(a,int(x['start']))>=.3*(b-a): matches.add(g)
            elif g==ref: matches.add(g)
        covered.update(matches); hits.append(bool(matches))
    return dict(completeness=int(len(covered)==len(gold)),recall=len(covered)/len(gold),precision=sum(hits)/8,mrr=next((1/i for i,v in enumerate(hits,1) if v),0)),covered


def cost(records,key):
    by=defaultdict(list)
    for r in records:
        for event in r['calls']: by[event['service']].append(event)
    return dict(question_ms_sum=sum(r[key] for r in records),services={s:dict(calls=len(ev),ms=sum(e['ms'] for e in ev),missing_usage=sum(not e.get('usage') for e in ev),tokens=dict(sum((Counter({k:v for k,v in (e.get('usage') or {}).items() if type(v)==int}) for e in ev),Counter()))) for s,ev in by.items()})


def summary(items):
    metrics=defaultdict(list); records=defaultdict(list); counts=Counter(); branches=Counter(); errors=Counter(); examples=[]
    for row,base,b in items:
        for name,r in [('baseline',base),('B',b)]:
            metrics[name].append(score(row,r['top10'])[0]); records[name].append(r)
        p=OUT/(row['qid']+'.json')
        if not p.exists(): continue
        r=json.loads(p.read_text(encoding='utf8')); records['adaptive'].append(r); m,end=score(row,r['final8']); start=score(row,base['top10'])[1]; metrics['adaptive'].append(m)
        s=r['status']; counts[s]+=1
        if r.get('error'): errors[r['error']]+=1
        first=r['steps'][0]['decision']['action'] if r['steps'] else s; branches[first]+=1
        counts['answer_full']+=s=='answer' and m['completeness']==1
        counts['answer_missing']+=s=='answer' and not m['completeness']
        counts['early_answer_missing']+=s=='answer' and not m['completeness'] and len(r['queries'])<2
        counts['first_answer_missing']+=first=='answer' and not m['completeness']
        counts['at_budget']+=r['at_budget']
        if r['queries']:
            counts['searched']+=1; counts['spans_gained']+=len(end-start); counts['spans_lost']+=len(start-end); counts['improved']+=len(end)>len(start); counts['worsened']+=len(start)>len(end)
        if s=='ask' and len(examples)<5: examples.append([row['qid'],r['steps'][-1]['decision']['text']])
    n=len(items)
    rates={k:counts[k]/n for k in ('answer_full','answer_missing','early_answer_missing','ask')}
    historical_failures={a:sum(bool(r.get('error')) for r in records[a]) for a in ('baseline','B')}
    reused=[b for row,b,_ in items if len(b['top10'])>=8]
    return dict(n=n,rates=rates,historical_failures=historical_failures,reused_first_round=cost(reused,'ms'),span_net=counts['spans_gained']-counts['spans_lost'],recorded=len(records['adaptive']),means={arm:{k:mean(r[k] for r in rs) for k in rs[0]} for arm,rs in metrics.items()},counts=dict(counts),first=dict(branches),errors=dict(errors),asks=examples,cost={arm:cost(rs,'new_ms' if arm=='adaptive' else 'ms') for arm,rs in records.items()})

if __name__=='__main__':
    d.docs={r['chunk_ref']:r for r in d.rows('chunks-full.csv')}; items=load()
    result={k:summary(v) for k,v in [('v3',items[:117]),('crossdoc',items[117:]),('all',items)]}; save(OUT/'summary.json',result)
    print(json.dumps({k:{p:v[p] for p in ('recorded','means','counts','first','errors')} for k,v in result.items()},ensure_ascii=True,indent=1))
