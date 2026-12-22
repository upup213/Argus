package org.example.agent.tool;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

@Component
@ConditionalOnProperty(name="argus.logging.provider", havingValue="loki")
public class LokiLogQueryProvider implements LogQueryProvider {
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final String base;
    private final ObjectMapper mapper;
    private final Set<String> instances;

    public LokiLogQueryProvider(@Value("${argus.logging.loki.base-url:http://localhost:3100}") String base,
                                @Value("${argus.logging.instance:seckill-01}") String instanceId, ObjectMapper mapper) {
        this.base = base;
        this.instances = new HashSet<>(Arrays.asList(instanceId.split(",")));
        this.mapper = mapper;
    }

    static String redact(String line) {
        String clean = line.replaceAll("(?i)(password|passwd|token|secret|authorization|cookie|api[_-]?key|bearer|://[^/ ]+@).*", "[REDACTED]")
                .replaceAll("1[3-9][0-9]{9}", "[PHONE]")
                .replaceAll("[\\w.+-]+@[\\w.-]+", "[EMAIL]");
        return clean.substring(0, Math.min(400, clean.length()));
    }

    public Result fetch(String instance, Instant start, Instant end, boolean errorsOnly, int limit) {
        if (limit > 50) return new Result("INVALID_SCOPE",instance,start,end,List.of());
        return lookup(instance, start, end, errorsOnly, limit, "");
    }

    @Override
    public Result fetchTrace(String instance, Instant start, Instant end, String businessTraceId, boolean errorsOnly, int limit) {
        if (limit > 50) return new Result("INVALID_SCOPE",instance,start,end,List.of());
        if (businessTraceId == null || !businessTraceId.matches("[a-zA-Z0-9_-]{8,64}"))
            return new Result("INVALID_TRACE", instance, start, end, List.of());
        return lookup(instance, start, end, errorsOnly, limit, " |= \"[" + businessTraceId + "]\"");
    }

    @Override
    public Result window(String instance, Instant start, Instant end) {
        var rows = new ArrayList<Entry>();
        Instant cursor = end;
        long deadline = System.nanoTime() + Duration.ofMillis(3500).toNanos();
        int pages = 0;
        int bytes = 0;
        while (pages < 20 && System.nanoTime() < deadline) {
            var page = lookup(instance,start,cursor,false,1000,"");
            pages++;
            if (!Set.of("OK","EMPTY").contains(page.status())) {
                if (rows.isEmpty()) return page;
                break;
            }
            var entries = page.entries();
            boolean full = entries.size() == 1000;
            // Re-read the entire boundary timestamp. Loki end is exclusive.
            Instant boundary = full ? entries.get(999).time() : null;
            boolean collision = full && entries.get(0).time().equals(boundary);
            for (Entry entry : entries) {
                if (full && !collision && entry.time().equals(boundary)) break;
                bytes += 96 + entry.message().getBytes(StandardCharsets.UTF_8).length;
                if (rows.size() == 12000 || bytes > 3000000)
                    return new Result("OK",instance,start,end,rows,true,pages);
                rows.add(entry);
            }
            if (!full) return new Result(rows.isEmpty() ? "EMPTY" : "OK",instance,start,end,rows,false,pages);
            if (collision) break;
            cursor = boundary.plusNanos(1);
        }
        return new Result(rows.isEmpty() ? "TIMEOUT" : "OK",instance,start,end,rows,true,pages);
    }

    private Result lookup(String instance, Instant start, Instant end, boolean errorsOnly, int limit, String filter) {
        if (!instances.contains(instance) || !instance.matches("[A-Za-z0-9_.:-]{1,100}") ||
                start == null || end == null || !start.isBefore(end) ||
                Duration.between(start,end).compareTo(Duration.ofHours(1)) > 0 || limit < 1 || limit > 1000) {
            return new Result("INVALID_SCOPE", instance, start, end, List.of());
        }
        String query = "{job=\"seckill\",service_name=\"seckill-app\",instance=\"" + instance + "\"}"
                + filter + (errorsOnly ? " |~ \"(?i)error|exception|fatal|timeout\"" : "");
        return request(instance,start,end,limit,query,Map.of("instance",instance));
    }

    @Override
    public Result assetErrors(String environment, String job, String instance, String serviceName,
                              Instant start, Instant end) {
        // An explicitly configured legacy stream must have no environment label.
        var labels = Map.of("job",job,"instance",instance,"service_name",serviceName,"environment",environment);
        if (labels.values().stream().anyMatch(v -> !v.matches("[A-Za-z0-9_.:-]{0,100}"))
                || job.isEmpty() || instance.isEmpty() || serviceName.isEmpty()
                || start==null || end==null || !start.isBefore(end) || start.isBefore(end.minusSeconds(900)))
            return new Result("INVALID_SCOPE",instance,start,end,List.of());
        String selector = labels.entrySet().stream().map(e -> e.getKey()+"=\""+e.getValue()+"\"")
                .collect(java.util.stream.Collectors.joining(",","{","}"));
        return request(instance,start,end,20,selector+" |~ \"(?i)error|exception|fatal|timeout\"",labels);
    }

    private Result request(String instance, Instant start, Instant end, int limit, String query, Map<String,String> labels) {
        try {
            URI uri = URI.create(base + "/loki/api/v1/query_range?query=" +
                    URLEncoder.encode(query, StandardCharsets.UTF_8) + "&start=" + start +
                    "&end=" + end + "&direction=backward&limit=" + limit);
            var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5));
            String traceId = org.slf4j.MDC.get("traceId");
            if (traceId != null) request.header("X-Trace-Id", traceId);
            org.example.common.RequestEvidence.hit(org.example.common.RequestEvidence.Entry.LOKI);
            var response = client.send(request.GET().build(),
                    HttpResponse.BodyHandlers.ofInputStream());
            com.fasterxml.jackson.databind.JsonNode root;
            try (var body = response.body()) {
                if (response.statusCode() != 200) throw new IllegalStateException();
                int maxBytes = 4 * 1024 * 1024;
                byte[] bytes = body.readNBytes(maxBytes + 1);
                if (bytes.length > maxBytes) throw new IllegalStateException();
                root = mapper.readTree(bytes);
            }
            var streams = root.path("data").path("result");
            if (!"success".equals(root.path("status").asText()) || !streams.isArray()) throw new IllegalStateException();
            List<Entry> lines = new ArrayList<>();
            for (var stream : streams) {
                if (labels.entrySet().stream().anyMatch(e -> !e.getValue().equals(stream.path("stream").path(e.getKey()).asText())) ||
                        !stream.path("values").isArray()) throw new IllegalStateException();
                for (var pair : stream.get("values")) {
                    Instant time = Instant.ofEpochSecond(0, Long.parseLong(pair.get(0).asText()));
                    if (!time.isBefore(start) && time.isBefore(end))
                        lines.add(new Entry(time, redact(pair.get(1).asText())));
                }
            }
            lines.sort(Comparator.comparing(Entry::time).reversed());
            return new Result(lines.isEmpty() ? "EMPTY" : "OK", instance, start, end,
                    lines.stream().limit(limit).toList());
        } catch (Exception ex) {
            if (ex instanceof InterruptedException) Thread.currentThread().interrupt();
            return new Result(ex instanceof HttpTimeoutException ? "TIMEOUT" : "UNAVAILABLE", instance, start, end, List.of());
        }
    }
}
