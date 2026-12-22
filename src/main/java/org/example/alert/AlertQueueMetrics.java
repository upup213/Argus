package org.example.alert;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@ConditionalOnProperty(prefix="alerting", name="enabled", havingValue="true")
@org.springframework.context.annotation.DependsOn("alertingSchemaInitializer")
class AlertQueueMetrics {
    private final JdbcTemplate db;
    private volatile Map<String,Object> stats = Map.of();

    AlertQueueMetrics(JdbcTemplate db, MeterRegistry registry) {
        this.db = db;
        for (String key : new String[]{"pending","running","retry","dead","leaders","oldest","sample"}) {
            String name = switch (key) {
                case "oldest" -> "argus.alert.queue.oldest.seconds";
                case "sample" -> "argus.alert.queue.sample.timestamp.seconds";
                default -> "argus.alert.queue." + key;
            };
            Gauge.builder(name, this, q -> ((Number)q.stats.getOrDefault(key, Double.NaN)).doubleValue())
                    .register(registry);
        }
    }

    @Scheduled(fixedDelayString="${alerting.analysis.metrics-ms:10000}")
    void refresh() {
        stats = db.queryForMap("""
                SELECT count(*) FILTER (WHERE analysis_status='pending') AS pending,
                       count(*) FILTER (WHERE analysis_status='running') AS running,
                       count(*) FILTER (WHERE analysis_status='retry') AS retry,
                       count(*) FILTER (WHERE analysis_status='dead') AS dead,
                       count(distinct coalesce(analysis_leader,id)) FILTER (WHERE analysis_status='running') AS leaders,
                       coalesce(extract(epoch FROM now()-min(created_at)
                         FILTER (WHERE analysis_status IN ('pending','retry'))),0) AS oldest,
                       extract(epoch FROM now()) AS sample
                FROM alert_events WHERE analysis_status IN ('pending','running','retry','dead')
                """);
    }
}
