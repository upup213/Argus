"""Verify unified task evidence offline and regenerate cases.csv in the report directory."""
import csv
import json
from datetime import datetime
from pathlib import Path

import argparse
from collections import Counter


def load(name):
    report = json.loads((HERE / name).read_text(encoding='utf-8'))
    assert report['sha256'] == SHA, name
    return report


def fields(line):
    return dict(pair.split('=', 1) for pair in line.split() if '=' in pair)


def check_web(name, size, hits):
    report = load(name)
    assert report['cleanup'] == 'complete' and report['noPublishedPorts']
    cases = report['cases'] + report['alerts'] + report['feishu']
    assert len(cases) == report['total'] == size
    traces = set()
    for case in cases:
        terminal = fields(case['terminal'])
        assert terminal['trace_id'] not in traces, case['id']
        traces.add(terminal['trace_id'])
        assert int(terminal['prometheus']) == case['calls'] and terminal['loki'] == '0'
        if 'path' in case:
            assert terminal['trace_id'] == case['id'] and terminal['route'] == case['route']
            assert terminal['path'] == case['path'] and terminal['outcome'] == 'COMPLETE'
            assert terminal['async_worker'] == str(case['path'].endswith('_stream')).lower()
            assert terminal['planner'] == terminal['executor'] == '0'
            assert int(terminal['model']) == case['model']
    assert sum(c['calls'] for c in cases) == len(report['prometheus']) == hits
    for q in report['prometheus']:
        assert q['query'] == 'up{job="redis-exporter",instance="redis-uat-1",argus_env="lab"}'
        assert q['step'] == 15
        if report['semantic']:
            start, end = (datetime.fromisoformat(q[k].replace('Z', '+00:00')) for k in ('start','end'))
            assert (end - start).total_seconds() == 600
    return report


def main():
    if not __debug__:
        raise RuntimeError('Assertions required')
    joint = check_web('joint.json', 62, 8)
    event = joint['joint']['eventId']
    assert joint['joint']['incidentVersionUnchanged'] and joint['joint']['roomDelivery'] == 'outbox only'
    assert any(a['eventId'] == event and a['status'] == 'resolved' for a in joint['alerts'])
    assert len(joint['feishu']) == 8 and all(f['eventId'] == event for f in joint['feishu'])
    alert = load(alert_file)
    assert alert['cleaned'] and len(alert['cases']) == 6 and len(alert['automaticCases']) == 3
    lines = alert['automaticTerminals']
    assert len(lines) == len({fields(line)['trace_id'] for line in lines}) == 6
    assert sum(fields(line)['route'] == 'ALERT_DEPLOYMENT' for line in lines) == 1
    for line in lines:
        t = fields(line)
        assert t['route'] in ('ALERT_DEPLOYMENT', 'ALERT_DEPLOYMENT_DENIED')
        allowed = t['route'] == 'ALERT_DEPLOYMENT'
        assert t['model'] == t['planner'] == t['loki'] == '0' and t['async_worker'] == 'true'
        assert int(t['prometheus']) == int(allowed) and (int(t['executor']) > 0) == allowed
    shared = check_web('redis-shared.json', 16, 3)
    memory = check_web('memory-semantic.json', 30, 2)
    assert shared['semantic'] and memory['semantic'] and shared['sharedFocus'] and not memory['sharedFocus']
    checks = shared['sharedChecks']
    assert checks['redisKeyCount'] == len(checks['ttlMs']) == 2 and checks['storedOnlyVersionAndAssetIds']
    assert all(0 < ttl <= 1800000 for ttl in checks['ttlMs'])
    locations = [c for c in memory['cases'] if 'location-follow-' in c['id']]
    assert {c['path'] for c in locations} == {'/api/chat', '/api/chat_stream'}
    assert all(c['route']=='ASSET' and c['model']==1 and c['calls']==0 and 'redis-solo' in c['reply'] for c in locations)
    counts = Counter()
    for report in (joint, shared, memory):
        for group in ('cases','alerts','feishu'):
            for case in report[group]:
                for task in case.get('tasks', []):
                    assert task['request_bound'] == task['actor_bound'] == 'true', case['id']
                    assert task['scope'] == {'ASSET':'ASSET_READ', 'CONSULT':'MANUAL_READ', 'CHANGE':'NONE',
                                             'INVESTIGATE':'PROMETHEUS_UP', 'REVIEW':'EVENT_READ'}[task['intent']]
                    counts[task['source'],task['intent']] += 1
    assert {source for source, intent in counts} == {'WEB','FEISHU','ALERT','MANUAL_API'}
    assert all(counts['WEB',intent] > 0 for intent in ['CONSULT','ASSET','INVESTIGATE','REVIEW','CHANGE'])
    assert counts['MANUAL_API','INVESTIGATE'] == 2 and counts['ALERT','INVESTIGATE'] == 1
    if (HERE / 'memory.json').exists():
        recall = load('memory.json')
        assert recall['cleaned'] and recall['result'] == 'INCIDENT_RECALL_PASS'
    print('Validated task records:', sum(counts.values()))
    with (HERE / 'cases.csv').open('w', encoding='utf-8-sig', newline='') as stream:
        out = csv.writer(stream)
        out.writerow(['suite','case','status','evidence'])
        for group in ('cases', 'alerts', 'feishu'):
            for c in joint[group]:
                out.writerow(['joint',c['id'],'PASS',c['terminal']])
        for group in ('cases', 'automaticCases'):
            for i, text in enumerate(alert[group]):
                out.writerow(['alert-regression', text, 'PASS', f'{alert_file}#/{group}/{i}'])
        for suite, report in [('redis-shared',shared), ('memory-semantic',memory)]:
            for c in report['cases']:
                out.writerow([suite,c['id'],'PASS',c['terminal']])
            print(suite, len(report['cases']), 'model calls', sum(c['model'] for c in report['cases']))
    print('PASS: 62 joint, 46 additional Web, 6 + 3 replay groups')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('directory', type=Path)
    parser.add_argument('sha256', help='Expected SHA-256 of the packaged JAR')
    args = parser.parse_args()
    HERE = args.directory
    SHA = args.sha256.lower()
    alert_file = 'automatic.json' if (HERE / 'automatic.json').exists() else 'alert-regression.json'
    main()
