"""Replay completed audits from request-hash caches without network or result changes."""
import hashlib
import json
from collections import Counter, defaultdict
import audit
from run import OUT, ROOT, CACHE, MODEL, read, save


def cached(stage, prompt, data):
    body = dict(model=MODEL, temperature=0, enable_thinking=False, max_tokens=3600,
                response_format={'type':'json_object'}, messages=[dict(role='system', content=prompt),
                dict(role='user', content=json.dumps(data, ensure_ascii=False))])
    digest = hashlib.sha256(json.dumps(body,sort_keys=True).encode()).hexdigest()
    return json.loads(read(CACHE/f'{stage}-{digest}.json')['raw'])


def verify_saved(path, actual):
    assert read(path) == actual, path


def first(v, k):
    if k == 'correct':
        pts = v.get('fact',v['judgment']).get('points',[])
        if v.get('review',{}).get('correct') is False: return False
        if not pts or any(p.get('unknown') for p in pts): return None
    elif v['issues']: return None
    return v[k]


audit.call = cached
audit.save = verify_saved
stats = defaultdict(Counter)
history = defaultdict(Counter)
shared = Counter()
pending = []
for q in read(OUT/'manifest.json')['questions']:
    qid = q['qid']; arms = read(OUT/'results'/f'{qid}.json')['conditions']
    expected = dict(q['conditions'])
    if q['history']:
        step = read(ROOT/'adaptive_eval_results'/f'{qid}.json')['steps'][0]
        expected['historical'] = step['top8']
        assert len(step['top8']) == 8 and arms['historical']['answer'] == step['decision']['text']
    assert set(arms) == set(expected) and all(arms[k]['refs']==v for k,v in expected.items())
    path = OUT/'audit_results'/f'{qid}.json'
    if not path.exists(): pending.append(qid); continue
    audit.audit(q)
    a = read(path); s = q['dataset']; assert set(a)==set(arms)
    for stage in ['first','audit']:
        def val(k,field): return first(arms[k],field) if stage=='first' else a[k][field]
        st = stats[stage+'/'+s]; full = val('full','passed'); st['full_'+str(full)] += 1
        drops = [val(k,'passed') for k in arms if k.startswith('drop ')]
        if full and all(sp['covered'] for sp in q['spans']):
            st.update(loss=drops.count(False), omit=drops.count(True), unknown=drops.count(None))
            st['partial' if None in drops else 'all_loss' if not any(drops) else 'all_omit' if all(drops) else 'mixed'] += 1
        if full is False: st['reverse'] += drops.count(True)
        if q['history']: history[stage][f"{val('historical','correct')}/{val('historical','support')}"] += 1
    if s=='crossdoc-v1':
        tier=len(q['conditions']['full']); group=stats[f'audit/crossdoc/{tier}']; group['questions']+=1
        if a['full']['passed'] and all(sp['covered'] for sp in q['spans']):
            group['eligible']+=1
            drops=[v['passed'] for k,v in a.items() if k.startswith('drop ')]
            group.update(loss=drops.count(False),omit=drops.count(True),unknown=drops.count(None))
    if a['full']['passed'] and first(arms['full'],'passed') and all(sp['covered'] for sp in q['spans']):
        for k in a:
            if k.startswith('drop '): shared[f"{first(arms[k],'passed')}/{a[k]['passed']}"] += 1
result=dict(stats=stats,history=history,shared_full_drop_transitions=shared,pending=pending)
save(OUT/'offline_comparison.json',result)
print(json.dumps(result,ensure_ascii=False))
