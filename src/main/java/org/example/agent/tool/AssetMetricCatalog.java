package org.example.agent.tool;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.asset.Assets;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Instant;
import java.util.*;

@Component
@ConditionalOnProperty(name="alerting.enabled", havingValue="true")
public class AssetMetricCatalog {
    public record Entry(String id, String series, String description) {}
    public record Binding(String profile, String environment, String service, String deployment,
                          String job, String instance) {}
    public record Config(Map<String,List<Entry>> profiles, List<Binding> bindings) {}
    private final Config config;
    private final Assets assets;
    private final PrometheusMetrics client;

    public AssetMetricCatalog(Assets assets, PrometheusMetrics client, ObjectMapper mapper,
                              @Value("${argus.metrics.catalog:classpath:metric-catalog.json}") Resource file) throws IOException {
        this.assets = assets;
        this.client = client;
        try (var in = file.getInputStream()) {
            config = mapper.readerFor(Config.class)
                    .with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .with(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION).readValue(in);
        }
        for (var entries : config.profiles.values()) {
            Set<String> ids = new HashSet<>(), series = new HashSet<>();
            if (entries.isEmpty() || entries.size()>32) throw new IllegalArgumentException("Invalid profile size");
            for (Entry e : entries) {
                if (!e.id.matches("[A-Z][A-Z0-9_]{0,39}") || !e.series.matches("[a-zA-Z_:][a-zA-Z0-9_:]{0,127}")
                        || !ids.add(e.id) || !series.add(e.series) || e.description.isBlank()
                        || e.description.length()>120 || e.description.contains("\n"))
                    throw new IllegalArgumentException("Invalid catalog metric");
            }
        }
        Set<List<String>> seen = new HashSet<>();
        for (Binding b : config.bindings) {
            if (!config.profiles.containsKey(b.profile)
                    || !seen.add(List.of(b.environment,b.job,b.instance))
                    || !b.instance.matches("[A-Za-z0-9_.:-]{1,100}")
                    || !List.of(b.environment,b.service,b.deployment,b.job).stream()
                            .allMatch(s -> s.matches("[A-Za-z0-9_.-]{1,100}")))
                throw new IllegalArgumentException("Invalid catalog binding");
        }
    }

    public Optional<Bound> bind(JsonNode labels, Instant at) {
        for (String key : List.of("environment","env","argus_env")) {
            if (labels.has(key) && !labels.path("environment").asText().equals(labels.path(key).asText()))
                return Optional.empty();
        }
        return config.bindings.stream().filter(b -> b.environment.equals(labels.path("environment").textValue())
                && b.service.equals(labels.path("service").textValue()) && b.job.equals(labels.path("job").textValue())
                && b.instance.equals(labels.path("instance").textValue())
                && (!labels.has("deployment") || b.deployment.equals(labels.path("deployment").textValue())))
                .filter(b -> authorized(b,at)).findFirst().map(b -> new Bound(b,at));
    }

    private boolean authorized(Binding b, Instant at) {
        var then = assets.list(b.environment,at);
        var now = assets.list(b.environment,null);
        for (var rows : List.of(then,now)) {
            var matches = rows.values().stream().map(Assets.Version::asset)
                    .filter(a -> a.active() && a.kind()==Assets.Kind.DEPLOYMENT && a.prometheus()!=null
                            && b.job.equals(a.prometheus().job()) && b.instance.equals(a.prometheus().instance())).toList();
            if (matches.size()!=1) return false;
            var d = matches.get(0);
            if (!b.deployment.equals(d.id()) || !b.service.equals(d.service()) || d.host()==null) return false;
            for (String id : List.of(d.id(),d.host(),d.service())) {
                var version = rows.get(id);
                if (version==null || !version.asset().active() || !version.equals(now.get(id))) return false;
            }
            if (rows.get(d.host()).asset().kind()!=Assets.Kind.HOST ||
                    rows.get(d.service()).asset().kind()!=Assets.Kind.SERVICE) return false;
        }
        return true;
    }

    public final class Bound {
        private final Binding binding;
        private final Instant start, end;
        private final Map<String,Entry> entries = new LinkedHashMap<>();

        private Bound(Binding b, Instant at) {
            binding = b;
            end = at;
            var rows = assets.list(b.environment,at);
            var deployment = rows.get(b.deployment).asset();
            start = java.util.stream.Stream.of(at.minusSeconds(900), rows.get(b.deployment).since(),
                    rows.get(b.service).since(), rows.get(deployment.host()).since()).max(Instant::compareTo).orElseThrow();
            config.profiles.get(b.profile).forEach(e -> entries.put(e.id,e));
        }

        public Instant start() { return start; }

        // Inline discovery in the planner prompt, without spending an extra model turn.
        public Map<String,String> listMetrics() {
            var descriptions = new LinkedHashMap<String,String>();
            entries.forEach((id,e) -> descriptions.put(id,e.description));
            return Collections.unmodifiableMap(descriptions);
        }

        @Tool(description="Query a configured metric in the current authorized alert window.")
        public PrometheusMetrics.Result queryMetricRange(String metric, String instance, String start, String end) {
            Entry entry = entries.get(metric);
            if (entry==null || !binding.instance.equals(instance) || !this.end.toString().equals(end)
                    || !this.start.toString().equals(start) || !this.start.isBefore(this.end) || !authorized(binding,this.end))
                return new PrometheusMetrics.Result("INVALID_SCOPE","",List.of());
            String query = entry.series+"{environment=\""+binding.environment+"\",service=\""+binding.service
                    +"\",job=\""+binding.job+"\",instance=\""+binding.instance+"\"}";
            return client.fetch(query,this.start,this.end);
        }
    }
}
