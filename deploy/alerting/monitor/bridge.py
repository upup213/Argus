"""Internal-only Prometheus bridge. The mTLS ingress exposes only POST /argus/telemetry."""
import json
import logging
from logging.handlers import RotatingFileHandler
import math
import time
from http.server import HTTPServer, BaseHTTPRequestHandler
from collect import FIELDS


def validate(body, now):
    at = body['at']
    if set(body) != {'at','data'} or type(at) not in (int,float) or not math.isfinite(at) or not -5 <= now-at <= 60 or set(body['data']) != set(FIELDS):
        raise ValueError()
    for job, values in body['data'].items():
        required = {'collected','healthy',*FIELDS[job]} if values['collected'] else {'collected'}
        if set(values)!=required or any(type(v)!=int or v<0 for v in values.values()):
            raise ValueError()
        if values['collected']>1 or values.get('healthy',0)>1:
            raise ValueError()
    return at, body['data']


def render(snapshot, job, now):
    at, samples = snapshot
    age = max(0,now-at)
    lines = [f'argus_dependency_sample_timestamp_seconds {at}']
    if age>90 or job not in samples:
        return lines+['argus_dependency_collected 0']
    return lines+[f'argus_dependency_{name} {value}' for name,value in samples[job].items()]


class Bridge(BaseHTTPRequestHandler):
    def setup(self):
        self.request.settimeout(5)
        super().setup()

    def log_message(self,*args):
        pass

    def do_GET(self):
        job = self.path.removeprefix('/metrics/')
        if job not in FIELDS:
            return self.send_error(404)
        text = '\n'.join(render(self.server.snapshot,job,time.time()))+'\n'
        self.send_response(200)
        self.send_header('Content-Type','text/plain; version=0.0.4')
        self.end_headers()
        self.wfile.write(text.encode())

    def do_POST(self):
        try:
            size = int(self.headers.get('Content-Length',0))
            if not 0<size<=65536:
                raise ValueError()
            body = json.loads(self.rfile.read(size))
            if self.path=='/argus/telemetry':
                snapshot = validate(body,time.time())
                if snapshot[0]<=self.server.snapshot[0]:
                    raise ValueError()
                self.server.snapshot = snapshot
            elif self.path=='/worker':
                records = []
                for item in body['alerts']:
                    labels = item['labels']
                    if labels['component']!='argus-worker':
                        raise ValueError()
                    records.append(dict(at=time.time(), status=item['status'],
                                        alert=labels['alertname'], severity=labels['severity']))
                if not records:
                    raise ValueError()
                for record in records:
                    logging.warning(json.dumps(record))
            else:
                return self.send_error(404)
        except (ValueError,KeyError,TypeError,OverflowError):
            return self.send_error(400)
        self.send_response(204)
        self.end_headers()


if __name__=='__main__':
    logging.basicConfig(handlers=[RotatingFileHandler('/state/worker.log',maxBytes=1048576,backupCount=4),
                                  logging.StreamHandler()],format='%(message)s')
    server=HTTPServer(('',9188),Bridge)
    server.snapshot=(0,{})
    server.serve_forever()
