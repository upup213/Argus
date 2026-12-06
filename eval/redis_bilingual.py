"""python eval/redis_bilingual.py [fresh_output_stem]"""
import hashlib
import json
import re
import sys
import time
import types
from collections import Counter
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import numpy as np
import dev_paired as d
from crossdoc_docgraph import DATA, HISTORY, score_pool, METRICS, load

PROMPT = 'Translate the question into faithful English for Redis documentation retrieval. Preserve literal commands, parameters, key patterns, version numbers, constraints, and every subquestion. Do not answer or add commands or hints. Return JSON {"translation":"..."}. Question:\n'


def paired(row, hist):
    q = row['query']
    zh = hist['candidates']
    assert hist['query'] == q and zh == hist['original_candidates'] and len(set(zh)) == len(zh) == 30
    calls = []
    r = dict(arm='bilingual', calls=calls, candidates=[], top10=[], degraded=[])
    start = time.perf_counter()
    try:
        try:
            en = d.chat(PROMPT + q, calls)['translation']
        finally:
            for e in calls:
                e['stage'] = 'translation'
        assert isinstance(en,str) and en.strip(), 'empty_translation'
        r['english_query'] = en
        terms = re.findall(r'[A-Za-z0-9]+(?:[.:{}*-]+[A-Za-z0-9{}*-]*)*', q)
        r['missing_literals'] = [s for s in terms if s not in en]
        english = d.hybrid(en, calls)
        r['english_candidates'] = english
        assert len(set(english)) == len(english) == 30, 'english_pool_size'
        pool = d.fuse([zh, english])
        replay = types.FunctionType(d.run.__code__, dict(d.run.__globals__, hybrid=lambda query,log:pool))
        selected = replay(q, 'C')
        for e in selected['calls']:
            e['stage'] = 'selection'
        calls.extend(selected.pop('calls')); selected.pop('arm'); selected.pop('original_candidates')
        r.update(selected)
    except Exception as exc:
        r['error'] = d.err(exc)
    r['ms'] = 1000*(time.perf_counter()-start)
    r['estimated_serial_ms'] = r['ms'] + sum(e['ms'] for e in hist['calls'] if e['service'] in ('embedding','milvus'))
    for arm in (hist,r):
        d.evaluate(row,arm); score_pool(row,arm)
    return dict(qid=row['qid'], query=q, n=int(row['min_chunks']), C=hist, bilingual=r)


def aggregate(rs):
    services = {}
    for e in (e for r in rs for e in r['calls']):
        item = services.setdefault(e.get('stage',e['service']),dict(calls=0,usage_missing=0,tokens=Counter()))
        item['calls'] += 1; item['usage_missing'] += int(not e.get('usage'))
        item['tokens'].update({k:v for k,v in (e.get('usage') or {}).items() if type(v)==int})
    return dict(metrics={k:np.mean([r[k] for r in rs]) for k in METRICS}, failed=[r['qid'] for r in rs if 'error' in r], degraded=[r['qid'] for r in rs if r['degraded']], cost=services, latency_ms_p50_p95={k:np.percentile([r[k] for r in rs],[50,95]).tolist() for k in ('ms','estimated_serial_ms') if k in rs[0]})


def main():
    stem = sys.argv[1] if len(sys.argv)>1 else 'redis_bilingual_v1'
    path = d.ROOT/(stem+'.jsonl'); summary = d.ROOT/(stem+'.summary.json')
    assert not summary.exists()
    hashes = {k:hashlib.sha256((d.ROOT/k).read_bytes()).hexdigest() for k in (DATA,HISTORY,'dev_paired.py','chunks-full.csv','crossdoc_docgraph.py',Path(__file__).name)}
    for k,v in json.loads((d.ROOT/'crossdoc_paired_full.summary.json').read_text())['inputs_sha256'].items():
        assert hashes[k] == v, k
    rows = [r for r in d.rows(DATA) if r['domain']=='redis' and r['split']=='dev' and r['should_refuse']=='0']
    assert Counter(r['min_chunks'] for r in rows)=={'2':6,'3':6,'4':6}
    hist = {r['qid']:r for r in load(d.ROOT/HISTORY) if r['arm']=='C'}
    d.init()
    with path.open('x',encoding='utf8') as f, ThreadPoolExecutor(max_workers=4) as executor:
        for pair in executor.map(paired, rows, [hist[r['qid']] for r in rows]):
            f.write(json.dumps(pair,ensure_ascii=False)+'\n'); f.flush()
    pairs = load(path)
    result = dict(inputs_sha256=hashes, accounting='C: historical measured wall time/calls. bilingual: fresh translation + English hybrid + fusion + selection; estimated_serial_ms adds historical Chinese embedding and Milvus HTTP time only. Initialization and evaluation excluded. Provider tokens only; Milvus reports no token usage.', groups={})
    for n in (0,2,3,4):
        sub = [p for p in pairs if not n or p['n']==n]
        group = {a:aggregate([p[a] for p in sub]) for a in ('C','bilingual')}
        group['paired'] = {k:{label:[p['qid'] for p in sub if sign*(p['bilingual'][k]-p['C'][k])>0] for label,sign in [('gain',1),('loss',-1)]} for k in METRICS}
        result['groups'][n or 'all'] = group
    with summary.open('x',encoding='utf8') as f:
        json.dump(result,f,ensure_ascii=False,indent=2)


if __name__=='__main__':
    main()
