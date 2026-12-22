package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "ARGUS_ALERT_LEASE_TEST_JDBC",
        matches = "jdbc:postgresql://127\\.0\\.0\\.1:[0-9]+/argus_alert_lease_test")
class AlertEventLeasePostgresTest {
    private static final Instant START = Instant.parse("2026-01-01T00:00:00Z");
    private static final int MAX_ATTEMPTS = 3;
    private JdbcTemplate admin;
    private String schema;
    private JdbcTemplate db;
    private AlertEventRepository repository;

    @BeforeEach
    void createSchema() {
        String url = System.getenv("ARGUS_ALERT_LEASE_TEST_JDBC");
        String password = System.getenv("ARGUS_ALERT_LEASE_TEST_PASSWORD");
        admin = new JdbcTemplate(new DriverManagerDataSource(url, "argus", password));
        schema = "lease_" + UUID.randomUUID().toString().replace("-", "");
        admin.execute("CREATE SCHEMA " + schema);
        var ds = new DriverManagerDataSource(url + "?currentSchema=" + schema, "argus", password);
        new ResourceDatabasePopulator(new ClassPathResource("db/alert-events-schema.sql")).execute(ds);
        db = new JdbcTemplate(ds);
        repository = new AlertEventRepository(db, new ObjectMapper(), new DataSourceTransactionManager(ds));
    }

    @AfterEach
    void dropSchema() {
        if (schema != null) {
            admin.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
        }
    }

    @Test
    void resolvedExpiredLeaseIsSkippedBelowAndAtAttemptLimit() {
        for (int limit : new int[]{MAX_ATTEMPTS, 1}) {
            var start = START.plusSeconds(limit);
            var firing = event(start, false);
            var id = repository.upsert(firing, true).id();
            var lost = repository.claimNext(limit);
            assertEquals(id, lost.id());
            assertEquals(id, repository.upsert(event(start, true), true).id());
            assertNull(repository.claimNext(limit));
            assertEquals("running", repository.findById(id).analysisStatus());

            expire(id);
            assertNull(repository.claimNext(limit));
            var result = repository.findById(id);
            assertEquals("resolved", result.status());
            assertEquals("skipped", result.analysisStatus());
            assertEquals(1, result.analysisAttempts());
            assertEquals("worker lease expired after alert resolved", result.analysisError());
            assertCleared(id);
            assertFalse(repository.markSucceeded(lost, "late report"));
            repository.markFailed(lost, "late failure", limit);
            assertEquals(result, repository.findById(id));
        }
    }

    @Test
    void liveLeaseCanFinishAfterRecoveryAndKeepItsReport() {
        var id = repository.upsert(event(START, false), true).id();
        var claim = repository.claimNext(MAX_ATTEMPTS);
        repository.upsert(event(START, true), true);
        assertNull(repository.claimNext(MAX_ATTEMPTS));
        assertTrue(repository.markSucceeded(claim, "in-flight report"));
        assertEquals("resolved", repository.findById(id).status());
        assertEquals("in-flight report", repository.findById(id).analysisReport());
    }

    @Test
    void expiredFiringLeaseIsReclaimedAndOldAttemptCannotWrite() {
        var id = repository.upsert(event(START, false), true).id();
        var old = repository.claimNext(MAX_ATTEMPTS);
        expire(id);
        var replacement = repository.claimNext(MAX_ATTEMPTS);
        assertEquals(id, replacement.id());
        assertEquals(2, replacement.attempt());
        assertFalse(repository.markSucceeded(old, "stale"));
        repository.markFailed(old, "stale", MAX_ATTEMPTS);
        assertEquals("running", repository.findById(id).analysisStatus());
        assertNull(repository.findById(id).analysisError());
        assertTrue(repository.markSucceeded(replacement, "current"));
        assertEquals("current", repository.findById(id).analysisReport());
    }

    @Test
    void retryWaitsUntilDueAndExhaustedAttemptsBecomeDead() {
        var id = repository.upsert(event(START, false), true).id();
        var first = repository.claimNext(MAX_ATTEMPTS);
        repository.markFailed(first, "transient model failure", MAX_ATTEMPTS);
        assertEquals("retry", repository.findById(id).analysisStatus());
        assertNull(repository.claimNext(MAX_ATTEMPTS));
        db.update("UPDATE alert_events SET next_attempt_at = now() - interval '1 second' WHERE id = ?", id);
        assertEquals(2, repository.claimNext(MAX_ATTEMPTS).attempt());
        expire(id);
        var last = repository.claimNext(MAX_ATTEMPTS);
        assertEquals(MAX_ATTEMPTS, last.attempt());
        expire(id);
        assertNull(repository.claimNext(MAX_ATTEMPTS));
        var result = repository.findById(id);
        assertEquals("dead", result.analysisStatus());
        assertEquals("worker lease expired after final attempt", result.analysisError());
        assertCleared(id);
        assertFalse(repository.markSucceeded(last, "too late"));
    }

    @Test
    void transientFailureCanRecoverAndFinalFailureCannotRetry() {
        var id = repository.upsert(event(START, false), true).id();
        var first = repository.claimNext(2);
        repository.markFailed(first, "temporary", 2);
        db.update("UPDATE alert_events SET next_attempt_at = now() WHERE id = ?", id);
        var second = repository.claimNext(2);
        assertEquals(2, second.attempt());
        assertTrue(repository.markSucceeded(second, "recovered"));
        assertEquals("recovered", repository.findById(id).analysisReport());

        var failingId = repository.upsert(event(START.plusSeconds(60), false), true).id();
        var failing = repository.claimNext(1);
        assertEquals(failingId, failing.id());
        repository.markFailed(failing, "persistent", 1);
        assertEquals("dead", repository.findById(failingId).analysisStatus());
        assertEquals("persistent", repository.findById(failingId).analysisError());
        assertNull(repository.claimNext(1));
        assertCleared(failingId);
    }

    @Test
    void tenConcurrentDeliveriesAndClaimsUseOneEventAndOneAttempt() throws Exception {
        var firing = event(START, false);
        var deliveries = concurrently(() -> repository.upsert(firing, true));
        var id = deliveries.get(0).id();
        assertTrue(deliveries.stream().allMatch(result -> id.equals(result.id())));
        assertEquals(1, deliveries.stream().filter(AlertEventRepository.UpsertResult::inserted).count());
        assertEquals(10, repository.findById(id).repeatCount());
        assertEquals(1, db.queryForObject("SELECT count(*) FROM alert_events", Integer.class));
        var claims = concurrently(() -> repository.claimNext(MAX_ATTEMPTS));
        assertEquals(1, claims.stream().filter(claim -> claim != null && id.equals(claim.id())).count());
        assertEquals(1, repository.findById(id).analysisAttempts());
    }

    @Test
    void resolvedFirstAndLateFiringNeverReopenButNewStartCanBeClaimed() {
        var id = repository.upsert(event(START, true), true).id();
        assertEquals(id, repository.upsert(event(START, false), true).id());
        var original = repository.findById(id);
        assertEquals("resolved", original.status());
        assertEquals("skipped", original.analysisStatus());
        assertEquals(START.plusSeconds(30), original.endsAt());
        assertNull(repository.claimNext(MAX_ATTEMPTS));
        var next = repository.upsert(event(START.plusSeconds(60), false), true).id();
        assertNotEquals(id, next);
        assertEquals(next, repository.claimNext(MAX_ATTEMPTS).id());
    }

    private AlertEvent grouped(String name, String key, int seconds, String severity) {
        return new AlertEvent(name,name,name,"firing",severity,START.plusSeconds(seconds),null,
                Map.of("service","shop","environment","test","instance","box"),Map.of(),null,null,key,true);
    }

    @Test void cohortSharesLeaseAndReportWithoutLosingRecovery() throws Exception {
        var first=grouped("Redis","a",0,"warning");
        var id=repository.upsert(first,true).id();
        var leader=repository.upsert(grouped("HTTP","a",1,"critical"),true).id();
        repository.upsert(grouped("Threads","a",2,"warning"),true);
        repository.upsert(grouped("Logs","a",3,"warning"),true);
        assertEquals(1,concurrently(() -> repository.claimNext(3)).stream().filter(java.util.Objects::nonNull).count());
        assertEquals(4,db.queryForObject("select count(*) from alert_events where analysis_leader=?",Integer.class,leader));
        assertEquals(3,db.queryForObject("select count(*) from incident_members",Integer.class));
        var service=new IncidentService(db,repository,new ObjectMapper());
        assertEquals(leader,service.detail(id).get("incidentId"));
        db.update("update alert_events set status='resolved' where id=?",leader);
        db.update("update alert_events set processing_started_at=now()-interval '16 minutes'");
        var next=repository.claimNext(3);
        assertNotEquals(leader,next.id());
        assertEquals(2,repository.cohort(next).size());
        assertTrue(repository.markSucceeded(next,"one report"));
        assertEquals("skipped",repository.findById(leader).analysisStatus());
        assertEquals("one report",repository.findById(id).analysisReport());
        assertNull(repository.claimNext(3));
    }

    @Test void separateScopesAndLateSymptomsStayIndependent() {
        repository.upsert(grouped("one","a",0,"warning"),true);
        repository.upsert(grouped("two","b",1,"warning"),true);
        repository.upsert(grouped("three","a",100,"warning"),true);
        for(int i=0;i<3;i++) assertTrue(repository.cohort(repository.claimNext(3)).isEmpty());
        assertNull(repository.claimNext(3));
    }

    private void expire(UUID id) {
        assertEquals(1, db.update("""
                UPDATE alert_events SET processing_started_at = now() - interval '16 minutes'
                WHERE id = ? AND analysis_status = 'running'
                """, id));
    }

    private void assertCleared(UUID id) {
        assertEquals(Boolean.TRUE, db.queryForObject("""
                SELECT processing_started_at IS NULL AND next_attempt_at IS NULL FROM alert_events WHERE id = ?
                """, Boolean.class, id));
    }

    private static AlertEvent event(Instant startsAt, boolean resolved) {
        return new AlertEvent("lease-" + startsAt.getEpochSecond(), "lease-test", "LeaseTest",
                resolved ? "resolved" : "firing", "warning", startsAt,
                resolved ? startsAt.plusSeconds(30) : null, Map.of(), Map.of(), null, null);
    }

    private static <T> List<T> concurrently(Callable<T> operation) throws Exception {
        int count = 10;
        var pool = Executors.newFixedThreadPool(count);
        try {
            var barrier = new CyclicBarrier(count);
            var futures = new ArrayList<Future<T>>();
            for (int i = 0; i < count; i++) {
                futures.add(pool.submit(() -> {
                    barrier.await(15, TimeUnit.SECONDS);
                    return operation.call();
                }));
            }
            var results = new ArrayList<T>();
            for (var future : futures) {
                results.add(future.get(15, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }
}
