import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
import os
import subprocess
import uuid
import worker


class WorkerTest(unittest.TestCase):
    def test_large_window(self):
        with tempfile.TemporaryDirectory() as temp, patch.object(worker, 'ROOT', Path(temp)):
            key = str(uuid.uuid4()) + '_' + str(uuid.uuid4())
            rows = [dict(message='status=404 ms=3')] * 10000
            rows[5000] = dict(message='TimeoutException status=504 private')
            worker.investigate(dict(key=key, op='store', rows=rows))
            def query(op):
                return worker.investigate(dict(key=key, op=op))['summary']
            self.assertEqual(query('timeouts'), 'hits=1 lines=5001')
            self.assertIn('line=5001 status=504', query('context'))
            self.assertNotIn('private', query('context'))
            self.assertEqual(query('exceptions'), '1xTimeoutException')

    def test_isolation(self):
        with tempfile.TemporaryDirectory() as temp, patch.object(worker, 'ROOT', Path(temp)):
            key = str(uuid.uuid4()) + '_' + str(uuid.uuid4())
            def call(op, k=key):
                return worker.investigate(dict(key=k, op=op, rows=[
                    dict(message='private\nTimeoutException: timeout'),
                    dict(message='TimeoutException: timeout')]))
            self.assertEqual(call('store')['status'], 'OK')
            self.assertEqual(call('exceptions')['summary'], '2xTimeoutException')
            self.assertEqual(call('timeouts')['summary'], 'hits=2 lines=1,2')
            self.assertNotIn('private', str(call('failures')))
            self.assertEqual(call('failures', str(uuid.uuid4())+'_'+str(uuid.uuid4()))['status'], 'EXPIRED')
            with self.assertRaises(ValueError):
                call('failures', '../other')
            with self.assertRaises(ValueError):
                call('grep -r')
            with self.assertRaises(FileExistsError):
                call('store')
            with patch('worker.subprocess.run',side_effect=subprocess.TimeoutExpired('grep',1)):
                with self.assertRaises(subprocess.TimeoutExpired):
                    call('timeouts')
            os.utime(Path(temp, key+'.jsonl'),(0,0))
            worker.expire()
            self.assertEqual(call('timeouts')['status'], 'EXPIRED')


if __name__ == '__main__':
    unittest.main()
