package org.example.alert;

import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.UUID;

/** One durable trace per alert, with separate attempts and HTTP delivery IDs. */
final class AgentTrace implements AutoCloseable {
    private static final org.slf4j.Logger log = LoggerFactory.getLogger(AgentTrace.class);
    private final JdbcTemplate jdbc;
    private final UUID id;
    private final int attempt;
    private final String previous = MDC.get("traceId");

    AgentTrace(JdbcTemplate jdbc, UUID id, int attempt) {
        this.jdbc = jdbc;
        this.id = id;
        this.attempt = attempt;
        MDC.put("traceId", id.toString());
    }

    record Step(long sequence, Instant at, int attempt, int round, String stage, String outcome,
                long elapsedMs, String detail) {}

    void step(String stage, String outcome, int round, long started, String detail) {
        long ms = started == 0 ? 0 : (System.nanoTime() - started) / 1_000_000;
        log.info("agentloop traceId={} attempt={} round={} stage={} outcome={} elapsedMs={} detail={}",
                id, attempt, round, stage, outcome, ms, detail);
        try {
            jdbc.update("""
                    INSERT INTO alert_trace_steps(event_id,attempt,round_no,stage,outcome,elapsed_ms,detail)
                    VALUES (?,?,?,?,?,?,?)
                    """, id, attempt, round, stage, outcome, ms, detail);
        } catch (org.springframework.dao.DataAccessException ex) {
            log.warn("Trace persistence unavailable traceId={} stage={} error={}", id, stage, ex.getClass().getSimpleName());
        }
    }

    public void close() {
        if (previous == null) MDC.remove("traceId");
        else MDC.put("traceId", previous);
    }
}
