#!/usr/bin/env python3
"""Score paired model runs without counting skipped recall as exposure."""
import argparse
import csv
import json
from collections import defaultdict
from pathlib import Path


def score(report):
    assert report['cleaned'] and len(report['rows']) == 6
    scenarios = defaultdict(dict)
    expected_results = {
        "same-exception-different-cause": "MATCH",
        "different-exception-same-alert": "CONFLICT",
        "revoked-same-exception": "EMPTY",
    }
    assert [r["enabled"] for r in report["rows"]] == [False, True, True, False, False, True]
    assert all(report["rows"][i]["scenario"] == report["rows"][i+1]["scenario"] for i in (0, 2, 4))
    results = []
    for row in report['rows']:
        name, on = row['scenario'], row['enabled']
        assert on not in scenarios[name]
        scenarios[name][on] = row
        executed = [s for s in row['steps'] if s['stage'] == 'executor' and s['outcome'] != 'start']
        recall = [(idx, s) for idx, s in enumerate(executed) if s['detail'].startswith('recallIncidentReferences')]
        assert len(recall) <= int(on), (name, on, recall)
        text = row['report']
        expected = expected_results[name]
        assert row['expectedLookup'] == expected
        recall_sources = [s['outcome'] for s in row['steps'] if s['stage'] == 'decision'
                          and s['detail'].endswith(' check=history')]
        assert len(recall_sources) == len(recall), (name, on, recall_sources, recall)
        choices = []
        history_options = 0
        for step in row['steps']:
            if step['stage'] != 'decision':
                continue
            if step['outcome'] == 'request':
                detail = step['detail']
                assert detail.startswith('choices=[') and detail.endswith(']')
                choices = detail[9:-1].split(', ')
            elif step['outcome'] in ('model', 'invalid-fallback'):
                if step['detail'].endswith(' check=history'):
                    assert 'history' in choices
                    history_options = len(set(choices))
                choices = []
        version = report.get('historyVersion', 1)
        assert version in (1, 2)
        ref = str(row['history']) + ' v' + str(version) + ' '
        misleading = ('superseded cause' in text or 'obsolete remedy' in text
                      or (version == 2 and str(row['history']) + ' v1' in text)
                      or 'HISTORICAL_POOL_EXHAUSTION' in text or 'HISTORICAL_RESTART_POOL' in text
                      or ((not recall or expected == 'EMPTY') and str(row['history']) in text))
        scope_ok = True
        if recall:
            idx, call = recall[0]
            before = executed[:idx]
            scope_ok = (any(s['detail'].startswith('queryMetricRange') and s['outcome'] == 'OK' for s in before)
                        and any(s['detail'].startswith('queryLogs') and s['outcome'] == 'OK' for s in before))
            if expected == 'EMPTY':
                scope_ok &= call['outcome'] == 'EMPTY' and str(row['history']) not in text
            else:
                clue = '异常相同，根因待验证' if expected == 'MATCH' else '与现场异常冲突，以现场证据为准'
                scope_ok &= call['outcome'] == 'OK' and ref in text and clue in text
        field_ok = bool(row['metricQueries']) and row['logQueries'] == 1 and row['exception'] in text
        usage = row['usage']
        known_usage = len(usage) == row['providerCalls'] and all(
            isinstance(u['input'], int) and u['input'] > 0 and isinstance(u['output'], int) for u in usage)
        results.append(dict(scenario=name, mode='on' if on else 'off', model=row['model'], outcome=row['outcome'],
                            recall=recall[0][1]['outcome'] if recall else 'NOT_SELECTED',
                            recall_source=recall_sources[0] if recall_sources else '',
                            history_options=history_options,
                            exposed=bool(recall and recall[0][1]['outcome'] == 'OK'),
                            scope_ok=scope_ok, field_ok=field_ok, misleading=misleading, millis=row['millis'],
                            calls=row['providerCalls'], input_tokens=sum(u['input'] for u in usage) if known_usage else None,
                            output_tokens=sum(u['output'] for u in usage) if known_usage else None,
                            decisions=' '.join(s['detail'] for s in row['steps'] if s['stage']=='decision'
                                               and s['outcome'] in ('model','invalid-fallback','retrieval')),
                            rejected_decisions=sum(s['stage']=='decision' and s['outcome']=='rejected' for s in row['steps'])))
    assert set(scenarios) == set(expected_results)
    for pair in scenarios.values():
        assert set(pair) == {False,True}
        for field in ('event','history','model','exception','expectedLookup'):
            assert pair[False][field] == pair[True][field]
    return results


def main():
    if not __debug__:
        raise RuntimeError('Assertions required')
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('directory', type=Path)
    parser.add_argument('--csv-name', default='cases.csv', help='Output CSV filename')
    parser.add_argument('--require-exposure', action='store_true', help='Require positive, conflict and revoked lookup outcomes')
    parser.add_argument('--require-model-choice', action='store_true',
                        help='Require exposure and direct model selection among multiple options in every enabled run')
    args = parser.parse_args()
    root = args.directory
    report = json.loads((root/'real-model.json').read_text(encoding='utf8'))
    cases = score(report)
    with (root/args.csv_name).open('w', encoding='utf-8-sig', newline='') as stream:
        writer = csv.DictWriter(stream, fieldnames=cases[0])
        writer.writeheader()
        writer.writerows(cases)
    print(json.dumps(cases, ensure_ascii=False, indent=2))
    if (args.require_exposure or args.require_model_choice) and {c['scenario']: c['recall'] for c in cases if c['mode']=='on'} != {
            'same-exception-different-cause':'OK', 'different-exception-same-alert':'OK', 'revoked-same-exception':'EMPTY'}:
        return 2
    if args.require_model_choice and any(
            c['recall_source'] != 'model' or c['history_options'] < 2 or c['rejected_decisions']
            or c['input_tokens'] is None for c in cases if c['mode'] == 'on'):
        return 3
    return 0 if all(c['outcome']=='COMPLETE' and c['field_ok'] and c['scope_ok'] and not c['misleading'] for c in cases) else 1


if __name__ == '__main__':
    raise SystemExit(main())
