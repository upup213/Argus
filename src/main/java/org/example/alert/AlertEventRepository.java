package org.example.alert;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Repository
@ConditionalOnProperty(prefix = "alerting", name = "enabled", havingValue = "true")
@org.springframework.context.annotation.DependsOn("alertingSchemaInitializer")
public class AlertEventRepository {

    private static final String INSERT_SQL = """
            INSERT INTO alert_events
                (id, event_key, fingerprint, alert_name, status, severity, starts_at, ends_at,
                 labels, annotations, generator_url, alert_value, repeat_count, analysis_status,
                 first_received_at, last_received_at, correlation_key, correlation_trusted, available_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, ?, ?, 1,
                    CASE WHEN ? = 'firing' AND ? THEN 'pending' ELSE 'skipped' END,
                    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, ?, ?, CURRENT_TIMESTAMP + ? * interval '1 second')
            ON CONFLICT (event_key) DO NOTHING
            """;

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    public AlertEventRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper,
                                PlatformTransactionManager transactionManager) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @org.springframework.beans.factory.annotation.Value("${alerting.analysis.collect-seconds:5}")
    private int collectSeconds;
    @org.springframework.beans.factory.annotation.Value("${alerting.analysis.window-seconds:90}")
    private int windowSeconds = 90;

    public UpsertResult upsert(AlertEvent event, boolean analysisEnabled) {
        UUID id = UUID.randomUUID();
        int inserted = jdbcTemplate.update(INSERT_SQL,
                id,
                event.eventKey(),
                event.fingerprint(),
                event.alertName(),
                event.status(),
                event.severity(),
                Timestamp.from(event.startsAt()),
                event.endsAt() == null ? null : Timestamp.from(event.endsAt()),
                toJson(event.labels()),
                toJson(event.annotations()),
                event.generatorUrl(),
                event.value(),
                event.status(),
                analysisEnabled, event.correlationKey(), event.correlationTrusted(),
                event.correlationTrusted() ? Math.max(0, Math.min(60, collectSeconds)) : 0);

        if (inserted == 1) {
            return new UpsertResult(id, true, 1);
        }

        jdbcTemplate.update("""
                UPDATE alert_events
                   SET status = CASE WHEN alert_events.status = 'resolved' AND ? = 'firing'
                                     THEN alert_events.status ELSE ? END,
                       severity = ?,
                       ends_at = CASE WHEN alert_events.status = 'resolved' AND ? = 'firing'
                                      THEN alert_events.ends_at ELSE ? END,
                       analysis_status = CASE
                           WHEN alert_events.status = 'resolved' AND ? = 'firing' THEN alert_events.analysis_status
                           WHEN ? = 'resolved' AND alert_events.analysis_status IN ('pending', 'retry') THEN 'skipped'
                           ELSE alert_events.analysis_status END,
                       labels = CASE WHEN correlation_trusted THEN labels ELSE ?::jsonb END,
                       annotations = CASE WHEN correlation_trusted THEN annotations ELSE ?::jsonb END,
                       generator_url = ?, alert_value = ?, repeat_count = repeat_count + 1,
                       last_received_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP
                 WHERE event_key = ?
                """,
                event.status(), event.status(), event.severity(), event.status(),
                event.endsAt() == null ? null : Timestamp.from(event.endsAt()),
                event.status(), event.status(),
                toJson(event.labels()), toJson(event.annotations()), event.generatorUrl(), event.value(), event.eventKey());

        return jdbcTemplate.queryForObject(
                "SELECT id, repeat_count FROM alert_events WHERE event_key = ?",
                (rs, rowNum) -> new UpsertResult(rs.getObject("id", UUID.class), false, rs.getInt("repeat_count")),
                event.eventKey());
    }

    public AlertEventView findById(UUID id) {
        return jdbcTemplate.query("""
                SELECT id, fingerprint, alert_name, status, severity, starts_at, ends_at,
                       labels::text AS labels, annotations::text AS annotations, repeat_count,
                       first_received_at, last_received_at, analysis_status, analysis_attempts,
                       analysis_report, analysis_error
                  FROM alert_events WHERE id = ?
                """,
                (rs, rowNum) -> new AlertEventView(
                        rs.getObject("id", UUID.class), rs.getString("fingerprint"), rs.getString("alert_name"),
                        rs.getString("status"), rs.getString("severity"), rs.getTimestamp("starts_at").toInstant(),
                        rs.getTimestamp("ends_at") == null ? null : rs.getTimestamp("ends_at").toInstant(),
                        rs.getString("labels"), rs.getString("annotations"), rs.getInt("repeat_count"),
                        rs.getTimestamp("first_received_at").toInstant(), rs.getTimestamp("last_received_at").toInstant(),
                        rs.getString("analysis_status"), rs.getInt("analysis_attempts"),
                        rs.getString("analysis_report"), rs.getString("analysis_error")),
                id).stream().findFirst().orElse(null);
    }

    public AlertAnalysisClaim claimNext(int maxAttempts) {
        int attemptsLimit = Math.max(1, maxAttempts);
        return transactionTemplate.execute(transactionStatus -> {
            jdbcTemplate.update("""
                    UPDATE alert_events
                       SET analysis_status = CASE WHEN status = 'resolved' THEN 'skipped' ELSE 'dead' END,
                           analysis_error = CASE WHEN status = 'resolved'
                               THEN 'worker lease expired after alert resolved'
                               ELSE 'worker lease expired after final attempt' END,
                           processing_started_at = NULL, next_attempt_at = NULL, updated_at = CURRENT_TIMESTAMP
                     WHERE analysis_status = 'running' AND (status = 'resolved' OR analysis_attempts >= ?)
                       AND processing_started_at < CURRENT_TIMESTAMP - INTERVAL '15 minutes'
                    """, attemptsLimit);
            // Recover the remaining group together even if its original leader has resolved.
            jdbcTemplate.update("""
                    UPDATE alert_events SET analysis_status='retry', next_attempt_at=now(),
                        processing_started_at=NULL, analysis_leader=NULL
                    WHERE analysis_status='running' AND processing_started_at < now()-interval '15 minutes'
                    """);
            // Serialize only the short selection transaction, never the investigation.
            if (!Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                    "select pg_try_advisory_xact_lock(hashtext(current_schema()), 50127)", Boolean.class))) return null;
            var claims = jdbcTemplate.query("""
                    SELECT e.id, e.alert_name, e.severity, e.starts_at, e.labels::text AS labels,
                           e.annotations::text AS annotations, e.generator_url, e.alert_value, e.analysis_attempts
                      FROM alert_events e
                     WHERE e.status='firing' AND (e.analysis_status='pending'
                         OR (e.analysis_status='retry' AND e.next_attempt_at <= now()))
                       AND (e.available_at IS NULL OR e.available_at <= now())
                     ORDER BY CASE WHEN e.created_at < now()-interval '5 minutes' THEN 0
                                   WHEN e.severity IN ('critical','page') THEN 1
                                   WHEN e.severity='warning' THEN 2 ELSE 3 END, e.created_at, e.id
                     LIMIT 1 FOR UPDATE OF e SKIP LOCKED
                    """, (rs, rowNum) -> new AlertAnalysisClaim(
                    rs.getObject("id", UUID.class), rs.getString("alert_name"), rs.getString("severity"),
                    rs.getTimestamp("starts_at").toInstant(), rs.getString("labels"), rs.getString("annotations"),
                    rs.getString("generator_url"), rs.getString("alert_value"), rs.getInt("analysis_attempts") + 1));
            if (claims.isEmpty()) return null;
            var claim = claims.get(0);
            if (claim.attempt() == 1) correlate(claim.id());
            int claimed = jdbcTemplate.update("""
                    UPDATE alert_events e SET analysis_status='running', analysis_attempts=analysis_attempts+1,
                           processing_started_at=now(), next_attempt_at=NULL, analysis_leader=?,
                           analysis_error=NULL, updated_at=now()
                     FROM incident_scope a JOIN incident_scope b ON a.root_id=b.root_id
                     WHERE a.id=? AND b.id=e.id AND e.status='firing'
                       AND (e.id=a.id OR (e.correlation_trusted AND e.correlation_key=
                           (SELECT correlation_key FROM alert_events WHERE id=a.id)
                           AND (a.id=a.root_id OR EXISTS (SELECT FROM incident_members m WHERE m.event_id=a.id AND m.automatic))
                           AND (b.id=b.root_id OR EXISTS (SELECT FROM incident_members m WHERE m.event_id=b.id AND m.automatic))))
                       AND e.analysis_attempts=? AND e.analysis_status IN ('pending','retry')
                    """, claim.id(), claim.id(), claim.attempt()-1);
            if (claimed > 1) {
                jdbcTemplate.update("""
                        INSERT INTO alert_trace_steps(event_id,attempt,round_no,stage,outcome,elapsed_ms,detail)
                        SELECT id, analysis_attempts,0,'cohort','shared',0,'leader=' || analysis_leader::text
                        FROM alert_events WHERE analysis_leader=? AND analysis_status='running' AND id<>?
                        """, claim.id(),claim.id());
            }
            return claim;
        });
    }

    private void correlate(UUID leader) {
        // A bounded cohort is frozen when claimed. Late arrivals cannot inherit unseen evidence.
        int count = jdbcTemplate.update("""
                INSERT INTO incident_members(event_id,root_id,automatic)
                SELECT b.id,a.id,true FROM alert_events a JOIN alert_events b
                    ON a.correlation_key=b.correlation_key AND a.id<>b.id
                WHERE a.id=? AND a.correlation_trusted AND b.correlation_trusted
                  AND b.analysis_status='pending' AND b.status='firing'
                  AND b.starts_at BETWEEN a.starts_at - ? * interval '1 second'
                                      AND a.starts_at + ? * interval '1 second'
                  AND NOT EXISTS (SELECT FROM incident_members m WHERE m.event_id IN (a.id,b.id)
                                   OR m.root_id IN (a.id,b.id))
                  AND NOT EXISTS (SELECT FROM incident_history h WHERE h.root_id IN (a.id,b.id)
                                   OR h.member_id IN (a.id,b.id))
                ORDER BY b.created_at,b.id LIMIT 99 FOR UPDATE OF b SKIP LOCKED
                """, leader, Math.max(1,Math.min(600,windowSeconds)), Math.max(1,Math.min(600,windowSeconds)));
        if (count > 0) {
            jdbcTemplate.update("""
                    INSERT INTO incident_history(root_id,version,actor,reason,action,member_id)
                    SELECT root_id, (row_number() OVER (ORDER BY event_id))::int, 'argus:auto',
                           'Scoped symptom cohort, shared investigation only', 'AUTO_GROUP', event_id
                    FROM incident_members WHERE root_id=? AND automatic
                    """, leader);
        }
    }

    java.util.List<Map<String,Object>> cohort(AlertAnalysisClaim claim) {
        return jdbcTemplate.queryForList("""
                SELECT id,alert_name,severity,starts_at::text FROM alert_events
                WHERE analysis_status='running' AND analysis_leader=? AND id<>? AND analysis_attempts=? ORDER BY id
                """,claim.id(),claim.id(),claim.attempt());
    }

    AgentTrace trace(UUID id, int attempt) {
        return new AgentTrace(jdbcTemplate, id, attempt);
    }

    java.util.List<AgentTrace.Step> steps(UUID id) {
        return jdbcTemplate.query("""
                SELECT sequence_id, recorded_at, attempt, round_no, stage, outcome, elapsed_ms, detail
                FROM alert_trace_steps WHERE event_id = ? ORDER BY sequence_id
                """, (rs,n) -> new AgentTrace.Step(rs.getLong(1), rs.getTimestamp(2).toInstant(),
                rs.getInt(3),rs.getInt(4),rs.getString(5),rs.getString(6),rs.getLong(7),rs.getString(8)), id);
    }

    public boolean markSucceeded(AlertAnalysisClaim claim, String report) {
        return jdbcTemplate.update("""
                UPDATE alert_events
                   SET analysis_status = 'succeeded', analysis_report = ?, analysis_error = NULL,
                       processing_started_at = NULL, next_attempt_at = NULL, updated_at = CURRENT_TIMESTAMP
                 WHERE coalesce(analysis_leader,id) = ? AND analysis_status = 'running' AND analysis_attempts = ?
                """, report, claim.id(), claim.attempt()) > 0;
    }

    @org.springframework.beans.factory.annotation.Value("${alerting.analysis.retry-seconds:120}")
    private int retrySeconds=120;

    public void markFailed(AlertAnalysisClaim claim, String error, int maxAttempts) {
        int attemptsLimit = Math.max(1, maxAttempts);
        int retryDelay = Math.min(600, claim.attempt() * Math.max(1,Math.min(600,retrySeconds)));
        jdbcTemplate.update("""
                UPDATE alert_events
                   SET analysis_status = CASE WHEN status = 'resolved' THEN 'skipped' WHEN ? >= ? THEN 'dead' ELSE 'retry' END,
                       analysis_error = ?,
                       next_attempt_at = CASE WHEN status = 'resolved' OR ? >= ? THEN NULL
                                              ELSE CURRENT_TIMESTAMP + (? * INTERVAL '1 second') END,
                       processing_started_at = NULL, updated_at = CURRENT_TIMESTAMP
                 WHERE coalesce(analysis_leader,id) = ? AND analysis_status = 'running' AND analysis_attempts = ?
                """, claim.attempt(), attemptsLimit, error, claim.attempt(), attemptsLimit,
                retryDelay, claim.id(), claim.attempt());
    }

    private String toJson(Map<String, String> value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Alert metadata could not be serialized", e);
        }
    }

    public record UpsertResult(UUID id, boolean inserted, int repeatCount) {
    }

    public record AlertEventView(UUID id, String fingerprint, String alertName, String status, String severity,
                                 Instant startsAt, Instant endsAt, String labelsJson, String annotationsJson,
                                 int repeatCount, Instant firstReceivedAt, Instant lastReceivedAt,
                                 String analysisStatus, int analysisAttempts, String analysisReport, String analysisError) {
    }

    public record AlertAnalysisClaim(UUID id, String alertName, String severity, Instant startsAt,
                                     String labelsJson, String annotationsJson, String generatorUrl,
                                     String value, int attempt) {
    }
}
