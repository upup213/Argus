"""python eval/crossdoc_docgraph.py pilot | full | summary [--prefix crossdoc_docgraph_v1]"""
import argparse
import hashlib
import json
import os
import re
import time
import types
from collections import Counter, defaultdict
from concurrent.futures import ThreadPoolExecutor, as_completed
from pathlib import Path

import numpy as np
import dev_paired as d

HISTORY = 'crossdoc_paired_full.jsonl'
DATA = 'gold-set-crossdoc-v1.csv'
ARMS = ('doc', 'doc_graph')
METRICS = ('candidate_complete', 'documents_complete', 'completeness', 'recall', 'precision', 'mrr')


def load(path):
    return [json.loads(s) for s in path.read_text(encoding='utf8').splitlines()]


def graph_index():
    paths = {}
    for ref, x in d.docs.items():
        m = re.search(r'原文路径：content/(\S+?)(?:/_index)?\.md', x['content'])
        if m:
            paths['/' + m[1]] = x['source']
    graph = defaultdict(dict)
    facts = defaultdict(dict)
    for ref, x in d.docs.items():
        src = x['source']
        for m in re.finditer(r'\]\(([^\s)#]+)(?:#[^)]*)?\)', x['content']):
            target = m[1].rstrip('/')
            dst = paths.get(target) or (target if target in sources else None)
            if dst and dst != src:
                graph[src].setdefault(dst, dict(kind='link', ref=ref, quote=m[0]))
        header = []
        for line in x['content'].splitlines():
            if not line.startswith('|'):
                continue
            cells = [v.strip() for v in line.strip('|').split('|')]
            if any(v in cells for v in ('调用方', '错误码', '服务名')):
                header = cells
                continue
            row = dict(zip(header, cells))
            for col in ('调用方', '被调方', '所属服务', '服务名'):
                entity = row.get(col, '')
                if re.fullmatch('[a-z][a-z0-9-]+', entity):
                    facts[entity].setdefault(src, dict(role=col, ref=ref, quote=line))
    for entity, evidence in sorted(facts.items()):
        for src, left in evidence.items():
            for dst, right in evidence.items():
                if src != dst:
                    graph[src].setdefault(dst, dict(kind='shared_typed_service', entity=entity, left=left, right=right))
    return graph


def initialize():
    global sources, groups, graph, doc_bm, doc_vocab
    d.init()
    groups = defaultdict(list)
    for i, ref in enumerate(d.refs):
        groups[d.docs[ref]['source']].append(i)
    sources = list(groups)
    # Reconstruct unique source text by dropping chunk overlap using offsets.
    def text(src):
        end = 0
        for i in sorted(groups[src], key=lambda j: int(d.docs[d.refs[j]]['start'])):
            x = d.docs[d.refs[i]]
            yield x['content'][max(0, end-int(x['start'])):]
            end = max(end, int(x['end']))
    cv = d.CountVectorizer(analyzer=d.tokens)
    mat = cv.fit_transform(' '.join(text(s)) for s in sources).tocoo()
    dl = np.bincount(mat.row, weights=mat.data, minlength=len(sources))
    df = np.bincount(mat.col); tf = mat.data
    mat = mat.astype(float)
    mat.data = np.log1p((len(sources)-df[mat.col]+.5)/(df[mat.col]+.5))*2.2*tf/(tf+1.2*(.25+.75*dl[mat.row]/dl.mean()))
    doc_bm, doc_vocab = mat.tocsc(), cv.vocabulary_
    graph = graph_index()


def scores(q, matrix, vocab):
    return np.asarray(matrix[:, [vocab[w] for w in d.tokens(q) if w in vocab]].sum(axis=1)).ravel()


def candidates(q, seeds, expand):
    ds = scores(q, doc_bm, doc_vocab)
    order = [sources[i] for i in np.argsort(-ds, kind='stable') if ds[i] > 0]
    seed_docs = list(dict.fromkeys(d.docs[k]['source'] for k in seeds))
    selected = d.fuse([seed_docs, order])[:10]
    edges = {}
    if expand:
        for src in selected:
            for dst, edge in graph[src].items():
                if dst not in selected:
                    edges.setdefault(dst, dict(src=src, dst=dst, evidence=edge))
        # Reserve up to one third of document slots for query-ranked one-hop neighbors.
        neighbors = [s for s in order if s in edges][:3]
        selected = selected[:len(selected)-len(neighbors)] + neighbors
        edges = {s:edges[s] for s in neighbors}
    cs = scores(q, d.bm, d.vocab)
    buckets = [[d.refs[i] for i in sorted(groups[s], key=lambda i: -cs[i])] for s in selected]
    ks = []
    for rank in range(30):
        ks.extend(b[rank] for b in buckets if len(b)>rank)
        if len(ks)>=30:
            break
    ks = list(dict.fromkeys(ks + seeds))[:30]
    assert len(ks)==30
    return ks, selected, edges


def score_pool(row, r):
    covered = set()
    for k in range(0, len(r['candidates']), 5):
        part = dict(top10=r['candidates'][k:k+5]); d.evaluate(row, part)
        covered.update(part['covered5'])
    r['covered30'] = sorted(covered)
    r['candidate_complete'] = int(set(r['gold']) == covered)
    r['documents_complete'] = int({g.rsplit('@',1)[0] for g in r['gold']} <= {d.docs[k]['source'] for k in r['candidates']})


def run(row, hist, arm, signature):
    q, seeds = row['query'], hist['original_candidates']
    t = time.perf_counter()
    ks, selected, edges = candidates(q, seeds, arm==ARMS[1])
    local = (time.perf_counter()-t)*1000
    # Private function globals per request: execute C verbatim, substituting only retrieval.
    replay = types.FunctionType(d.run.__code__, dict(d.run.__globals__, hybrid=lambda q,log:ks))
    r = replay(q, 'C'); r['ms'] += local
    hybrid_ms = sum(e['ms'] for e in hist['calls'] if e['service'] in ('embedding','milvus'))
    base = candidates(q,seeds,False)[0] if arm==ARMS[1] else seeds
    r.update(arm=arm, signature=signature, original_candidates=seeds, documents=selected, edges=edges,
             local_retrieval_ms=local, hybrid_est_ms=hybrid_ms, estimated_e2e_ms=r['ms']+hybrid_ms,
             diff_against='doc' if arm==ARMS[1] else 'C', added=[k for k in ks if k not in base], removed=[k for k in base if k not in ks])
    d.evaluate(row,r); score_pool(row,r)
    return r


def summary(records, hashes):
    result = dict(inputs_sha256=hashes, latency_note='New E2E estimate adds historical C embedding+Milvus HTTP times to measured retrieval and C ranking. Index build excluded.', money=None, money_note='No billing rate supplied; usage is provider-reported.', results=[], paired=[], four_chunk={})
    for n in (0,2,3,4):
        sub = [r for r in records if not n or len(r['gold'])==n]
        arms = {a:{r['qid']:r for r in sub if r['arm']==a} for a in ('C',*ARMS)}
        for a, qs in arms.items():
            rs = list(qs.values()); calls=[e for r in rs for e in r['calls']]; tokens={}
            for service in sorted({e['service'] for e in calls}):
                es=[e for e in calls if e['service']==service]; cnt=Counter()
                for e in es:
                    cnt.update({k:v for k,v in (e.get('usage') or {}).items() if type(v)==int})
                tokens[service]=dict(calls=len(es),tokens=dict(cnt),missing_usage=sum(not e.get('usage') for e in es))
            result['results'].append(dict(arm=a,subset=n or 'all',n=len(rs),failed=sum('error' in r for r in rs),cost=tokens,
                **{k:np.mean([r[k] for r in rs]) for k in METRICS},
                measured_ms_p50_p95=np.percentile([r['ms'] for r in rs],[50,95]).tolist(),
                e2e_ms_p50_p95=np.percentile([r.get('estimated_e2e_ms',r['ms']) for r in rs],[50,95]).tolist()))
        for a,b in [('C','doc'),('C','doc_graph'),ARMS]:
            for k in METRICS:
                dif={q:r[k]-arms[a][q][k] for q,r in arms[b].items()}; up=[q for q,v in dif.items() if v>0]; down=[q for q,v in dif.items() if v<0]
                result['paired'].append(dict(subset=n or 'all',before=a,after=b,metric=k,gained=up,lost=down,net=len(up)-len(down),mean_delta=np.mean(list(dif.values()))))
        if n==4:
            result['four_chunk']={q:{a:{k:arms[a][q][k] for k in METRICS} for a in arms} for q in arms['C']}
    return result


def main():
    parser=argparse.ArgumentParser(); parser.add_argument('mode',choices=('pilot','full','summary')); parser.add_argument('--prefix',default='crossdoc_docgraph_v1'); args=parser.parse_args()
    assert re.fullmatch('[A-Za-z0-9_-]+',args.prefix) and args.prefix.startswith('crossdoc_docgraph_')
    path=d.ROOT/(args.prefix+'.jsonl')
    hashes={p:hashlib.sha256((d.ROOT/p).read_bytes()).hexdigest() for p in ('dev_paired.py',Path(__file__).name,HISTORY,DATA,'chunks-full.csv')}
    sig=hashlib.sha256(json.dumps(hashes,sort_keys=True).encode()).hexdigest()
    initialize()
    rows=[r for r in d.rows(DATA) if r['split']=='dev' and r['should_refuse']=='0']; assert len(rows)==54
    hist={r['qid']:r for r in load(d.ROOT/HISTORY) if r['arm']=='C'}
    assert set(hist)=={r['qid'] for r in rows} and all(hist[r['qid']]['query']==r['query'] and hist[r['qid']]['candidates']==hist[r['qid']]['original_candidates'] for r in rows)
    records=load(path) if path.exists() else []; done={(r['qid'],r['arm']) for r in records}
    assert len(done)==len(records) and all(r['signature']==sig for r in records)
    if args.mode!='summary':
        subset=rows[:2] if args.mode=='pilot' else rows
        with path.open('a',encoding='utf8') as f, ThreadPoolExecutor(max_workers=6) as pool:
            jobs=[pool.submit(run,row,hist[row['qid']],arm,sig) for row in subset for arm in ARMS if (row['qid'],arm) not in done]
            for future in as_completed(jobs):
                r=future.result(); f.write(json.dumps(r,ensure_ascii=False)+'\n'); f.flush(); os.fsync(f.fileno()); records.append(r)
    if args.mode=='pilot':
        pilot=[r for r in records if r['qid'] in {x['qid'] for x in rows[:2]}]; assert len(pilot)==4 and all(len(r['calls'])==1 and len(set(r['candidates']))==30 and len(r['top10'])==10 for r in pilot), [(r['qid'],r.get('error')) for r in pilot]; print('Pilot validated: 4 calls'); return
    assert len(records)==108
    for row in rows:
        r=hist[row['qid']]; score_pool(row,r); records.append(r)
    path.with_suffix('.summary.json').write_text(json.dumps(summary(records,hashes),ensure_ascii=False,indent=2),encoding='utf8')
    print('Completed: 108 new records and 54 historical controls')

if __name__=='__main__':
    main()
