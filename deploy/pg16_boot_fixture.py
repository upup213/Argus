"""Disposable PostgreSQL 16 and Java 17 fixture for verify_asset_boot.py on Linux."""
import atexit
import concurrent.futures
import contextlib
import os
import subprocess
import time
import uuid


def docker(*args, data=None, env=None):
    return subprocess.run(['docker', *args], check=True, input=data, stdout=subprocess.PIPE,
                          env=env, timeout=90).stdout


class PostgresFixture:
    restored = 'argus_boot_restored'
    worker_db = 'argus_boot_worker'
    current = 'argus_boot_current'

    def __init__(self):
        self.network = 'argus-boot-' + uuid.uuid4().hex[:12]
        self.db = self.network + '-pg'
        self.password = uuid.uuid4().hex
        self.results = {}
        self.created = False
        self.database_id = None
        atexit.register(self.close)

    def sql(self, db, query):
        return docker('exec', self.db, 'psql', '-XAtq', '-v', 'ON_ERROR_STOP=1', '-U', 'argus',
                      '-d', db, '-c', query).decode().strip()

    def setup(self, fresh, upgrade):
        assert len({fresh, upgrade, self.restored, self.worker_db, self.current}) == 5
        docker('network', 'create', '--internal', self.network)
        self.created = True
        self.database_id = docker('run', '--pull=never', '-d', '--name', self.db,
                                  '--network', self.network, '-e', 'POSTGRES_USER=argus',
                                  '-e', 'POSTGRES_PASSWORD', 'postgres:16-alpine',
                                  env={**os.environ, 'POSTGRES_PASSWORD': self.password}).decode().strip()
        for _ in range(60):
            if subprocess.run(['docker', 'exec', self.db, 'pg_isready', '-h', '127.0.0.1', '-U', 'argus'],
                              stdout=subprocess.DEVNULL).returncode == 0:
                break
            time.sleep(1)
        self.results['postgres'] = self.sql('argus', 'show server_version')
        assert self.results['postgres'].startswith('16.')
        for name in (fresh, upgrade, self.restored, self.worker_db, self.current):
            docker('exec', self.db, 'createdb', '-U', 'argus', name)
        self.ip = docker('inspect', '-f', '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}',
                         self.db).decode().strip()
        assert self.ip

    def audit(self, db):
        return self.sql(db, "select row_to_json(r) from asset_revision r order by revision")

    def backup(self, db):
        self.legacy_audit = self.audit(db)
        assert self.legacy_audit
        self.dump = docker('exec', self.db, 'pg_dump', '-U', 'argus', '-Fc', db)
        assert self.dump.startswith(b'PGDMP')

    def restore(self):
        docker('exec', '-i', self.db, 'pg_restore', '--exit-on-error', '-U', 'argus', '-d',
               self.restored, data=self.dump)
        assert self.audit(self.restored) == self.legacy_audit
        self.results['pre_upgrade_backup_restored'] = True

    def restore_current(self, db):
        audit = self.audit(db)
        assert audit.startswith(self.legacy_audit + '\n') and 'fixture-edge' in audit
        data = docker('exec', self.db, 'pg_dump', '-U', 'argus', '-Fc', db)
        docker('exec', '-i', self.db, 'pg_restore', '--exit-on-error', '-U', 'argus', '-d',
               self.current, data=data)
        assert self.audit(self.current) == audit
        self.results['restored_asset_audit_rows'] = len(audit.splitlines())
        self.results['current_backup_restored'] = True

    @contextlib.contextmanager
    def application(self, jar, db, env, worker):
        print('Starting', jar.name, db, 'worker' if worker else 'api', flush=True)
        settings = {k: v for k, v in env.items() if k not in
                    ('PATH', 'SystemRoot', 'TEMP', 'TMP', 'HOME', 'USERPROFILE', 'JAVA_HOME')}
        settings.update(ALERT_DATABASE_USERNAME='argus', ALERT_DATABASE_PASSWORD=self.password,
                        ALERT_ANALYSIS_ENABLED=str(worker).lower(), ALERTING_ANALYSIS_EVENT_ONLY='true',
                        ALERT_ANALYSIS_POLL_INTERVAL_MS='15000' if worker else '1000', LOGGING_PATTERN_LEVEL='%5p')
        args = [item for key in settings for item in ('-e', key)]
        cid = docker('run', '--pull=never', '-d', '--network', 'container:' + self.db, *args,
                     '-v', f'{jar.resolve()}:/app.jar:ro', 'eclipse-temurin:17-jre',
                     'java', '-Xmx1g', '-jar', '/app.jar', '--server.port=19957',
                     env={**os.environ, **settings}).decode().strip()
        try:
            yield 'http://' + self.ip + ':19957'
        except Exception:
            if os.getenv('BOOTCHECK_DIAGNOSTICS') == '1':
                print(docker('logs', '--tail', '35', cid).decode(), flush=True)
            raise
        finally:
            try:
                docker('stop', '-t', '4', cid)
            finally:
                docker('rm', '-fv', cid)

    def worker_test(self, start, call, jar):
        db = self.worker_db
        event = None
        lock = None

        def send(status):
            alert = dict(status=status, labels={'alertname': 'LeaseCheck', 'drill': 'true'},
                         startsAt='2026-01-01T00:00:00Z')
            if status == 'resolved':
                alert['endsAt'] = '2026-01-01T00:05:00Z'
            return call('/api/alerts', dict(status=status, receiver='lease', alerts=[alert]),
                        'POST', 202)['data']['eventIds'][0]

        def state():
            return self.sql(db, 'select status,analysis_status,analysis_attempts,repeat_count from alert_events')

        def wait_for(expected):
            for _ in range(70):
                if state() == expected:
                    return
                time.sleep(0.4)
            raise AssertionError((expected, state()))

        def claim():
            nonlocal event, lock
            with concurrent.futures.ThreadPoolExecutor(max_workers=10) as pool:
                ids = list(pool.map(send, ['firing'] * 10))
            assert len(set(ids)) == 1
            event = ids[0]
            # Hold dispatch trace insertion until this specific worker has stopped.
            lock = subprocess.Popen(['docker', 'exec', '-i', self.db, 'psql', '-XAtq', '-U', 'argus',
                                     '-d', db, '-v', 'ON_ERROR_STOP=1'], stdin=subprocess.PIPE,
                                    stdout=subprocess.PIPE, text=True)
            lock.stdin.write("BEGIN; LOCK alert_trace_steps IN SHARE MODE; SELECT 'locked';\n")
            lock.stdin.flush()
            assert lock.stdout.readline().strip() == 'locked'
            wait_for('firing|running|1|10')

        try:
            start(jar, db, claim, worker=True)
        finally:
            if lock:
                lock.communicate('ROLLBACK;\n', timeout=10)
        assert state() == 'firing|running|1|10'

        def recover():
            assert send('resolved') == event
            assert send('firing') == event
            assert state() == 'resolved|running|1|12'
            self.sql(db, "update alert_events set processing_started_at=now()-interval '16 minutes'")

        def check():
            wait_for('resolved|skipped|1|12')
            assert self.sql(db, 'select processing_started_at is null and next_attempt_at is null '
                            'and analysis_report is null from alert_events') == 't'
            assert call('/api/alerts/' + event)['data']['analysisStatus'] == 'skipped'

        start(jar, db, recover)
        start(jar, db, check, worker=True)
        return dict(event=event, concurrent_deliveries=10, worker_restart=state(), late_firing='PASS',
                    before_restart='firing|running|1|10', after_recovery='resolved|running|1|12')

    def close(self):
        if self.database_id:
            docker('rm', '-fv', self.database_id)
            self.database_id = None
        if self.created:
            docker('network', 'rm', self.network)
            self.created = False
