import json
import threading
import unittest
from http.server import HTTPServer
from unittest.mock import patch
from urllib.request import Request, urlopen
from urllib.error import HTTPError

from bridge import Bridge, FIELDS, render, validate


class MonitorTest(unittest.TestCase):
    def setUp(self):
        self.body = dict(at=100, data={
            k: dict.fromkeys(['healthy', 'collected', *fields], 1) for k, fields in FIELDS.items()
        })

    def test_expiry(self):
        self.body['data']['mysql'] = {'collected': 0}
        snapshot = validate(self.body, 110)
        self.assertIn('argus_dependency_healthy 1', render(snapshot, 'redis', 190))
        for job, now in [('redis',191), ('mysql',110)]:
            self.assertEqual(render(snapshot, job, now)[1:], ['argus_dependency_collected 0'])
        for now in [94, 161]:
            with self.assertRaises(ValueError):
                validate(self.body, now)
        self.body['data']['redis']['extra'] = 1
        with self.assertRaises(ValueError):
            validate(self.body, 110)

    def test_http(self):
        server = HTTPServer(('127.0.0.1', 0), Bridge)
        server.snapshot = (0, {})
        threading.Thread(target=server.serve_forever, daemon=True).start()
        self.addCleanup(server.server_close)
        self.addCleanup(server.shutdown)

        def post(path, body):
            request = Request('http://127.0.0.1:%d/' % server.server_port + path, json.dumps(body).encode())
            try:
                with urlopen(request, timeout=3) as response:
                    return response.status
            except HTTPError as error:
                error.close()
                return error.code

        with patch('bridge.time.time', return_value=105):
            self.assertEqual(post('argus/telemetry', self.body), 204)
            self.assertEqual(post('argus/telemetry', self.body), 400)
        worker = dict(status='firing', labels=dict(component='argus-worker', alertname='ArgusWorkerBacklog',
                                                   severity='warning'), annotations={'summary':'excluded'})
        with patch('bridge.logging.warning') as log:
            self.assertEqual(post('worker', {'alerts':[worker, dict(labels=dict(component='business'))]}), 400)
            log.assert_not_called()
            for status in ['firing','resolved']:
                worker['status'] = status
                self.assertEqual(post('worker', {'alerts':[worker]}), 204)
                record = json.loads(log.call_args.args[0])
                self.assertEqual(record['status'], status)
                self.assertEqual(set(record), {'at','status','alert','severity'})


if __name__ == '__main__':
    unittest.main()
