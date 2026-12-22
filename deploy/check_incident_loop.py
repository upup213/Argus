"""Check the two independent phase 8 loops and export the event evidence index."""
import argparse
import csv
import json
from datetime import datetime
from pathlib import Path


def check(directory, sha):
    rows = []
    seen = set()
    for filename, mode in [('final-vector.json', 'vector'), ('final-loop.json', 'bm25')]:
        report = json.loads((directory / filename).read_text(encoding='utf8'))
        assert report['cleaned'] and report['sha256'] == sha and report['retrieval'] == mode
        assert bool(report['indexTask']) == (mode == 'vector')
        first, second = report['events']
        assert first['reviewVersion'] == 1 and first['event'] + ' v1' in second['report']
        assert '历史案例参考' not in first['report'] and '异常相同，根因待验证' in second['report']
        instant = lambda t: datetime.fromisoformat(t.replace('Z', '+00:00'))
        assert instant(first['endsAt']) < instant(second['startsAt'])
        for i, event in enumerate((first, second)):
            uid = event['event']
            assert uid not in seen and instant(event['startsAt']) < instant(event['endsAt'])
            seen.add(uid)
            assert event['asset']['eventId'] == uid and event['asset']['target'] == report['asset']['target']
            assert event['asset']['samples'] >= event['asset']['successful'] > 0
            steps = event['steps']
            def locate(stage, outcome, detail):
                matches = [s['sequence'] for s in steps if s['stage'] == stage and s['outcome'] == outcome and detail in s['detail']]
                assert matches, (uid, stage, outcome, detail)
                return min(matches)
            order = [locate('webhook', 'firing', 'inserted=true'), locate('managed-manual', 'found', 'loop-book@1#'),
                     locate('executor', 'OK', 'queryInternalDocs ref=loop.md#'),
                     locate('executor', 'OK', 'queryMetricRange metric=PENDING'),
                     locate('executor', 'OK', 'queryLogsByTraceId rows=1'),
                     locate('decision', 'model', 'check=history'),
                     locate('executor', 'OK' if i else 'EMPTY', f'recallIncidentReferences cases={i}'),
                     locate('analysis', 'success', ''), locate('webhook', 'resolved', 'inserted=false')]
            assert order == sorted(order) and not any(s['outcome']=='TIMEOUT' for s in steps)
            notes = event['notices']
            assert set(notes) == {'firing','analysis','resolved'} and all(uid in v for v in notes.values())
            assert '告警触发' in notes['firing'] and '告警恢复' in notes['resolved']
            assert '内部文档已命中' in notes['analysis'] and '未取得可用证据' not in notes['analysis']
            assert ('历史案例命中 1 条' if i else '历史案例未命中') in notes['analysis']
            for tag in ('degraded=true', 'HISTORICAL_ONLY', 'FIXTURE_REMEDY'):
                assert tag not in event['report'] + ''.join(notes.values())
            rows.append([mode, uid, event['businessTraceId'], event['startsAt'], event['endsAt'], i, len(notes), filename])
    with (directory / 'events.csv').open('w',encoding='utf-8-sig',newline='') as f:
        writer = csv.writer(f)
        writer.writerow(['mode','event','business_trace','start','end','history_count','local_notices','source'])
        writer.writerows(rows)
    print('PASS: 4 distinct events, 2 review-to-recall pairs, 12 local notices')


if __name__ == '__main__':
    if not __debug__:
        raise RuntimeError('Assertions required')
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('directory',type=Path)
    parser.add_argument('sha256')
    args = parser.parse_args()
    check(args.directory,args.sha256.lower())
