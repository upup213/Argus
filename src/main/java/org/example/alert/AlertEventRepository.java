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
                 first_received_at, last_received_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, ?, ?, 1,
                    CASE WHEN ? = 'firing' AND ? THEN 'pending' ELSE 'skipped' END,
                    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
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
                analysisEnabled);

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
                       labels = ?::jsonb, annotations = ?::jsonb,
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
            var claims = jdbcTemplate.query("""
                    SELECT id, alert_name, severity, starts_at, labels::text AS labels,
                           annotations::text AS annotations, generator_url, alert_value, analysis_attempts
                      FROM alert_events
                     WHERE status = 'firing'
                       AND (analysis_status = 'pending'
                            OR (analysis_status = 'retry' AND next_attempt_at <= CURRENT_TIMESTAMP)
                            OR (analysis_status = 'running' AND analysis_attempts < ?
                                AND processing_started_at < CURRENT_TIMESTAMP - INTERVAL '15 minutes'))
                     ORDER BY created_at ASC
                     LIMIT 1 FOR UPDATE SKIP LOCKED
                    """, (rs, rowNum) -> new AlertAnalysisClaim(
                    rs.getObject("id", UUID.class), rs.getString("alert_name"), rs.getString("severity"),
                    rs.getTimestamp("starts_at").toInstant(), rs.getString("labels"), rs.getString("annotations"),
                    rs.getString("generator_url"), rs.getString("alert_value"), rs.getInt("analysis_attempts") + 1),
                    attemptsLimit);
            if (claims.isEmpty()) {
                return null;
            }
            AlertAnalysisClaim claim = claims.get(0);
            jdbcTemplate.update("""
                    UPDATE alert_events
                       SET analysis_status = 'running', analysis_attempts = ?,
                           processing_started_at = CURRENT_TIMESTAMP, next_attempt_at = NULL,
                           analysis_error = NULL, updated_at = CURRENT_TIMESTAMP
                     WHERE id = ?
                    """, claim.attempt(), claim.id());
            return claim;
        });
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
                 WHERE id = ? AND analysis_status = 'running' AND analysis_attempts = ?
                """, report, claim.id(), claim.attempt()) == 1;
    }

    public void markFailed(AlertAnalysisClaim claim, String error, int maxAttempts) {
        int attemptsLimit = Math.max(1, maxAttempts);
        int retryDelayMinutes = Math.min(10, claim.attempt() * 2);
        jdbcTemplate.update("""
                UPDATE alert_events
                   SET analysis_status = CASE WHEN status = 'resolved' THEN 'skipped' WHEN ? >= ? THEN 'dead' ELSE 'retry' END,
                       analysis_error = ?,
                       next_attempt_at = CASE WHEN status = 'resolved' OR ? >= ? THEN NULL
                                              ELSE CURRENT_TIMESTAMP + (? * INTERVAL '1 minute') END,
                       processing_started_at = NULL, updated_at = CURRENT_TIMESTAMP
                 WHERE id = ? AND analysis_status = 'running' AND analysis_attempts = ?
                """, claim.attempt(), attemptsLimit, error, claim.attempt(), attemptsLimit,
                retryDelayMinutes, claim.id(), claim.attempt());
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
