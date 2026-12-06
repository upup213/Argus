"""Audit completed checkpoints without network calls; export paired per-question scores."""
import csv
import json
from adaptive_score import score, d, OUT, load


def audit():
    d.docs = {x['chunk_ref']: x for x in d.rows('chunks-full.csv')}
    output = []
    for row, baseline, fixed in load():
        r = json.loads((OUT / (row['qid'] + '.json')).read_text(encoding='utf8'))
        steps = r['steps']
        assert len(r['queries']) <= 2 and len(steps) <= 3
        if steps:
            assert steps[0]['top8'] == baseline['top10'][:8]
        if not baseline['top10']:
            assert r['status'] == 'missing_first_round' and not r['calls']
        entry = dict(qid=row['qid'], query=row['query'], first=steps[0]['decision']['action'] if steps else r['status'], terminal=r['status'], searches=len(r['queries']))
        for arm,refs in [('baseline', baseline['top10']), ('B', fixed['top10']), ('adaptive', r['final8'])]:
            metrics, covered = score(row, refs)
            entry.update({arm+'_'+k: v for k,v in metrics.items()}); entry[arm+'_covered']=';'.join(sorted(covered))
        output.append(entry)
    assert len({x['qid'] for x in output}) == 171
    with (OUT/'paired_scores.csv').open('w', newline='',encoding='utf-8-sig') as f:
        writer=csv.DictWriter(f,fieldnames=output[0]); writer.writeheader(); writer.writerows(output)

if __name__=='__main__': audit()
