"""Local socket only. No paths, expressions or commands supplied by the caller."""
import json
import os
from pathlib import Path
import re
import socketserver
import subprocess
import time

ROOT = Path('/work')
SOCKET = Path('/ipc/log.sock')
TTL = 1800
MAX_BYTES = 4194304
PATTERN = r'[A-Z][a-zA-Z0-9]{1,60}(Exception|Error)'
PLANS = {
    'exceptions': [['grep', '-oE', PATTERN], ['sort'], ['uniq', '-c'], ['sort', '-rn'], ['head', '-5']],
    'timeouts': [['grep', '-inE', 'timeout|timed out|Connection is not available']],
    'failures': [['grep', '-inE', 'exception|error|fatal|status=5[0-9]{2}']],
}


def expire():
    for path in ROOT.glob('*.jsonl'):
        if time.time() - path.stat().st_mtime >= TTL:
            path.unlink()


def investigate(req):
    key = req['key']
    if not re.fullmatch('[a-f0-9-]{36}_[a-f0-9-]{36}', key):
        raise ValueError()
    path = ROOT / (key + '.jsonl')
    op = req['op']
    if op == 'store':
        rows = req['rows']
        if not 0 < len(rows) <= 12000:
            raise ValueError()
        data = b''.join((json.dumps(row, ensure_ascii=False) + '\n').encode() for row in rows)
        if len(data) > MAX_BYTES:
            raise ValueError()
        with path.open('xb') as out:
            out.write(data)
        return dict(status='OK', size=len(data))
    if op == 'context':
        if not path.exists():
            return dict(status='EXPIRED')
        # Never return arbitrary log snippets, only allowlisted fields.
        with path.open() as source:
            messages = [json.loads(line)['message'] for line in source]
        for i, message in enumerate(messages):
            if re.search(r'exception|error|fatal|timeout|timed out|status=5[0-9]{2}', message, re.I):
                parts = ['hit=' + str(i+1)]
                for j in range(max(0,i-1), min(len(messages),i+2)):
                    fields = re.findall(r'\b(?:status=[1-5][0-9]{2}|ms=[0-9]{1,8})\b', messages[j])
                    parts.append('line=' + str(j+1) + ' ' + ' '.join(fields[:2]))
                return dict(status='OK', summary=' '.join(parts).strip())
        return dict(status='EMPTY', summary='none')
    if op not in PLANS:
        raise ValueError()
    if not path.exists():
        return dict(status='EXPIRED')
    # One output line per entry, even with embedded newlines.
    commands = [['jq', '-r', '.message | gsub("[\\r\\n]"; " ")']] + PLANS[op]
    data = path.read_bytes()
    deadline = time.monotonic() + 1.2
    for command in commands:
        result = subprocess.run(command, input=data, capture_output=True,
                                env={'PATH': '/usr/bin:/bin', 'LC_ALL': 'C'},
                                timeout=max(.001, deadline - time.monotonic()))
        if result.returncode == 1 and command[0] == 'grep':
            return dict(status='EMPTY', summary='none')
        result.check_returncode()
        data = result.stdout
    if op == 'exceptions':
        summary = ','.join(n + 'x' + name for n, name in
                           re.findall(r'(\d+)\s+([A-Za-z0-9]+)', data.decode()))
    else:
        numbers = re.findall(rb'(?m)^([0-9]+):', data)
        summary = 'hits=' + str(len(numbers)) + ' lines=' + ','.join(n.decode() for n in numbers[:5])
    return dict(status='OK', summary=summary[:384])


class Handler(socketserver.StreamRequestHandler):
    def handle(self):
        self.request.settimeout(2)
        try:
            packet = self.rfile.readline(MAX_BYTES + 1)
            if len(packet) > MAX_BYTES:
                raise ValueError()
            result = investigate(json.loads(packet))
        except (TimeoutError, subprocess.TimeoutExpired):
            result = dict(status='TIMEOUT')
        except Exception:
            result = dict(status='UNAVAILABLE')
        self.wfile.write(json.dumps(result).encode() + b'\n')


class Server(socketserver.UnixStreamServer):
    def service_actions(self):
        expire()


if __name__ == '__main__':
    os.umask(0o077)
    SOCKET.unlink(missing_ok=True)
    with Server(str(SOCKET), Handler) as server:
        server.serve_forever(1)
