"""Run from a trusted client with the two API keys in its environment.
Usage: python joint_cloud_client.py ssh <host> 'cd <private-dir> && python3 -u verify_joint_investigation.py <ollama> <UTC>'
"""
import json
import os
import re
import subprocess
import sys
import urllib.request

PROVIDERS = {
    'qwen-plus': ('https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions', 'DASHSCOPE_API_KEY'),
    'deepseek-flash': ('https://api.deepseek.com/chat/completions', 'DEEPSEEK_API_KEY'),
}


def decision(turn, env):
    model = turn['model']
    url, key = PROVIDERS[model]
    choices, seen = turn['choices'], turn['seen']
    for value in (choices, seen):
        if not re.fullmatch(r'\[[a-zA-Z0-9_, ]{0,1024}\]', value):
            raise ValueError('invalid action list')
    prompt = ('你是只读告警调查 Planner。演练目标 AvailabilityCheck，指标提示 UP。按顺序检查 UP 和 logs，各一次。'
              '已经完成的动作列表为 '+seen+'。已经完成的动作不能重复。请选择下一步动作。可选动作列表为 '
              +choices+'。只输出一个动作的原文，大小写必须一致，不带括号、解释、序号或标点。')
    body = dict(model=model, stream=False, messages=[dict(role='user', content=prompt)])
    request = urllib.request.Request(url, json.dumps(body).encode(), {
        'Content-Type':'application/json', 'Authorization':'Bearer '+env[key]})
    with urllib.request.urlopen(request, timeout=17) as response:
        reply = json.load(response)
    choice = reply['choices'][0]['message']['content'].strip()
    if choice not in choices.strip('[]').split(', '):
        raise ValueError('out-of-list decision')
    print('real', model, choice, flush=True)
    return reply


def relay(output, commands, env):
    turns = []
    for line in output:
        if isinstance(line, bytes):
            line = line.decode()
        if not line.startswith('TURN '):
            print(line.strip(), flush=True)
            continue
        turn = json.loads(line[5:])
        turns.append(turn['model'])
        if len(turns) > 2:
            raise ValueError('turn limit')
        reply = decision(turn, env)
        commands.write(json.dumps(reply)+'\n')
        commands.flush()
    if turns != ['qwen-plus','deepseek-flash']:
        raise ValueError('provider sequence')


if __name__ == '__main__':
    if len(sys.argv)<3 or sys.argv[1]!='ssh':
        raise SystemExit(__doc__)
    clean_env = os.environ.copy()
    for _, name in PROVIDERS.values():
        del clean_env[name]
    with subprocess.Popen(sys.argv[1:], stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                          text=True, encoding='utf-8', env=clean_env) as proc:
        try:
            relay(proc.stdout, proc.stdin, os.environ)
        finally:
            proc.stdin.close()
        sys.exit(proc.wait(timeout=60))
