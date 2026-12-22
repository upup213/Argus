package org.example.agent.tool;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

@Component
public class PrometheusMetrics {
    public enum Metric {
        HTTP_RPS("sum(rate(http_server_requests_seconds_count{%s}[1m]))"),
        HTTP_5XX_RPS("sum(rate(http_server_requests_seconds_count{%s,status=~\"5..\"}[1m]))"),
        HEALTH_REQUESTS_40S("sum(increase(http_server_requests_seconds_count{%s,uri=\"/actuator/health\"}[40s]))"),
        HTTP_P99_SECONDS("histogram_quantile(0.99,sum by(job,instance,le)(rate(http_server_requests_seconds_bucket{%1$s,uri=~\"/api/.*\",uri!~\"/api/admin/.*\"}[1m])))"),
        HEAP_BYTES("sum(jvm_memory_used_bytes{%s,area=\"heap\"})"),
        CPU_RATIO("max by(job,instance)(system_cpu_usage{%1$s})"),
        ACTIVE("sum(hikaricp_connections_active{%s})"),
        MAX_POOL("sum(hikaricp_connections_max{%s})"),
        PENDING("sum by(job,instance)(hikaricp_connections_pending{%1$s})"),
        DISK_FREE_RATIO("min by(job,instance)(disk_free_bytes{%1$s} / disk_total_bytes{%1$s})"),
        HEAP_RATIO("sum by(job,instance)(jvm_memory_used_bytes{%1$s,area=\"heap\"}) / sum by(job,instance)(jvm_memory_max_bytes{%1$s,area=\"heap\"} > 0)"),
        REDIS_SECONDS("sum by(job,instance)(rate(lettuce_command_completion_seconds_sum{%1$s,command!=\"INFO\"}[1m])) / sum by(job,instance)(rate(lettuce_command_completion_seconds_count{%1$s,command!=\"INFO\"}[1m]))"),
        HTTP_5XX_RATIO("sum by(job,instance)(rate(http_server_requests_seconds_count{%1$s,uri=~\"/api/.*\",uri!~\"/api/admin/.*\",status=~\"5..\"}[1m])) / sum by(job,instance)(rate(http_server_requests_seconds_count{%1$s,uri=~\"/api/.*\",uri!~\"/api/admin/.*\"}[1m]))"),
        ORDER_RPS("sum by(job,instance)(rate(http_server_requests_seconds_count{%1$s,uri=\"/api/orders/{orderNo}\"}[1m]))"),
        REDIS_INFO_WINDOW_SECONDS("sum(increase(lettuce_command_completion_seconds_sum{%s,command=\"INFO\"}[50s]))"),
        UP("max(up{%s})");

        private final String template;
        Metric(String template) { this.template = template; }
    }

    public record Point(double epochSeconds, double value) {}
    public record Result(String status, String query, List<Point> samples) {}

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final ObjectMapper mapper;
    private final String base;
    private final Set<String> instances;

    public PrometheusMetrics(ObjectMapper mapper, @Value("${prometheus.base-url}") String base,
                             @Value("${argus.metrics.instances:seckill-01}") String instances) {
        this.mapper = mapper;
        this.base = base;
        this.instances = new HashSet<>(Arrays.asList(instances.split(",")));
    }

    public Result query(Metric metric, String instance, Instant start, Instant end) {
        return scopedQuery(metric, "seckill", instance, null, start, end);
    }

    /** Web investigation requires an exact environment label on the scraped series. */
    public Result deploymentAvailability(String environment, String job, String instance, Instant start, Instant end) {
        if (environment == null || !environment.matches("[A-Za-z0-9_.-]{1,64}") || start == null)
            return new Result("INVALID_SCOPE", "", List.of());
        return scopedQuery(Metric.UP, job, instance, environment, start, end);
    }

    Result scopedQuery(Metric metric, String job, String instance, String environment, Instant start, Instant end) {
        if (metric == null || job == null || !job.matches("[A-Za-z0-9_.-]{1,64}") || !instances.contains(instance) || !instance.matches("[A-Za-z0-9_.:-]{1,100}") ||
                end == null || (start != null && (!start.isBefore(end) ||
                Duration.between(start,end).compareTo(Duration.ofHours(1)) > 0))) {
            return new Result("INVALID_SCOPE", "", List.of());
        }
        String labels = "job=\"" + job + "\",instance=\"" + instance + "\"";
        if (environment != null) labels += ",argus_env=\"" + environment + "\"";
        String promql = environment != null && metric == Metric.UP ? "up{" + labels + "}" : metric.template.formatted(labels);
        return fetch(promql,start,end);
    }

    Result fetch(String promql, Instant start, Instant end) {
        String path = start == null ? "query?time=" + end :
                "query_range?start=" + start + "&end=" + end + "&step=15";
        try {
            URI uri = URI.create(base + "/api/v1/" + path + "&timeout=4s&query=" +
                    URLEncoder.encode(promql, StandardCharsets.UTF_8));
            var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5));
            String traceId = org.slf4j.MDC.get("traceId");
            if (traceId != null) request.header("X-Trace-Id", traceId);
            org.example.common.RequestEvidence.hit(org.example.common.RequestEvidence.Entry.PROMETHEUS);
            var response = client.send(request.GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) return new Result("HTTP_" + response.statusCode(), promql, List.of());
            var root = mapper.readTree(response.body());
            var data = root.path("data");
            var rows = data.path("result");
            if (!root.path("status").asText().equals("success") || !rows.isArray() || rows.size() > 1 ||
                    !data.path("resultType").asText().equals(start == null ? "vector" : "matrix"))
                return new Result("INVALID_RESPONSE", promql, List.of());
            if (rows.isEmpty()) return new Result("EMPTY", promql, List.of());
            Iterable<JsonNode> values = start == null ? List.of(rows.get(0).path("value")) : rows.get(0).path("values");
            List<Point> points = new ArrayList<>();
            for (var pair : values) {
                if (!pair.path(0).isNumber() || !pair.path(1).isTextual()) return new Result("INVALID_RESPONSE", promql, List.of());
                double value = Double.parseDouble(pair.get(1).asText());
                if (Double.isFinite(value)) points.add(new Point(pair.get(0).asDouble(), value));
            }
            return new Result(points.isEmpty() ? "NO_FINITE_DATA" : "OK", promql, points);
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            return new Result(e instanceof HttpTimeoutException ? "TIMEOUT" : "UNAVAILABLE", promql, List.of());
        }
    }
}
