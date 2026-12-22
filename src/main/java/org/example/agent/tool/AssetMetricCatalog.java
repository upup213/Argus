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
    public record Link(String deployment, List<String> metrics, boolean logs) {}
    public record Policy(Binding source, boolean logs, boolean legacyStream, List<Link> dependencies) {}
    public record Config(Map<String,List<Entry>> profiles, List<Binding> bindings, List<Policy> policies) {
        public Config { policies = policies == null ? List.of() : List.copyOf(policies); }
    }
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
        Set<List<String>> sources = new HashSet<>();
        for (Policy policy : config.policies) {
            Binding b = policy.source;
            boolean application = "seckill".equals(b.job) && "application".equals(b.profile);
            if ((!application && !config.bindings.contains(b)) || !sources.add(List.of(b.environment,b.job,b.instance))
                    || policy.dependencies.size()>5 || policy.legacyStream && !application
                    || !List.of(b.environment,b.service,b.deployment,b.job,b.instance).stream()
                        .allMatch(s -> s.matches("[A-Za-z0-9_.:-]{1,100}")))
                throw new IllegalArgumentException("Invalid investigation source");
            Set<String> targets = new HashSet<>();
            for (Link link : policy.dependencies) {
                Binding target = target(policy,link);
                if (!targets.add(link.deployment) || target.service.equals(b.service)
                        || link.metrics.size()>6 || !config.profiles.get(target.profile).stream()
                        .map(Entry::id).toList().containsAll(link.metrics))
                    throw new IllegalArgumentException("Invalid dependency grant");
            }
        }
    }

    private Binding target(Policy policy, Link link) {
        var targets = config.bindings.stream().filter(t -> t.environment.equals(policy.source.environment)
                && t.deployment.equals(link.deployment)).toList();
        if (targets.size()!=1) throw new IllegalArgumentException("Missing or ambiguous dependency binding");
        return targets.get(0);
    }

    public Optional<Bound> bind(JsonNode labels, Instant at) {
        for (String key : List.of("environment","env","argus_env")) {
            if (labels.has(key) && !labels.path("environment").asText().equals(labels.path(key).asText()))
                return Optional.empty();
        }
        return config.bindings.stream().filter(b -> matches(b,labels))
                .filter(b -> authorized(b,at)).findFirst().map(b -> new Bound(b,at));
    }

    private boolean matches(Binding b, JsonNode labels) {
        return b.environment.equals(labels.path("environment").textValue())
                && (!labels.has("env") || b.environment.equals(labels.path("env").textValue()))
                && (!labels.has("argus_env") || b.environment.equals(labels.path("argus_env").textValue()))
                && b.service.equals(labels.path("service").textValue()) && b.job.equals(labels.path("job").textValue())
                && b.instance.equals(labels.path("instance").textValue())
                && (!labels.has("deployment") || b.deployment.equals(labels.path("deployment").textValue()));
    }

    public Optional<AssetProbe> probe(JsonNode labels, Instant at, Optional<LogQueryProvider> logs) {
        return config.policies.stream().filter(p -> matches(p.source,labels) && authorized(p.source,at))
                .findFirst().map(p -> new AssetProbe(p,at,logs,assets,
                        b -> authorized(b,at), link -> target(p,link), b -> new Bound(b,at)));
    }

    public boolean requiresPolicy(JsonNode labels) {
        return config.policies.stream().anyMatch(p -> p.source.instance.equals(labels.path("instance").asText())
                && p.source.job.equals(labels.path("job").asText()));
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

    public record WebTools(Bound metrics, Optional<AssetProbe> probe) {}

    /** Web uses the same reviewed bindings, with a fresh user grant check before every read. */
    public Optional<WebTools> webTools(JsonNode labels, Instant from, Instant end,
                                        Optional<LogQueryProvider> logs, java.util.function.BooleanSupplier grant) {
        if (!from.isBefore(end) || from.isBefore(end.minusSeconds(3600))) return Optional.empty();
        var policy = config.policies.stream().filter(p -> matches(p.source,labels)).findFirst();
        var binding = policy.map(Policy::source).or(() -> config.bindings.stream().filter(b -> matches(b,labels)).findFirst());
        if (binding.isEmpty() || !grant.getAsBoolean() || !authorized(binding.get(),end)) return Optional.empty();
        var probe = policy.map(p -> new AssetProbe(p,end,logs,assets,b -> grant.getAsBoolean() && authorized(b,end),
                link -> target(p,link), b -> new Bound(b,end,from,grant),from));
        return Optional.of(new WebTools(new Bound(binding.get(),end,from,grant),probe));
    }

    public final class Bound {
        private final Binding binding;
        private final Instant start, end;
        private final Map<String,Entry> entries = new LinkedHashMap<>();

        private final java.util.function.BooleanSupplier grant;

        private Bound(Binding b, Instant at) {
            this(b,at,at.minusSeconds(900),() -> true);
        }

        private Bound(Binding b, Instant at, Instant earliest, java.util.function.BooleanSupplier grant) {
            this.grant = grant;
            binding = b;
            end = at;
            var rows = assets.list(b.environment,at);
            var deployment = rows.get(b.deployment).asset();
            start = java.util.stream.Stream.of(earliest, rows.get(b.deployment).since(),
                    rows.get(b.service).since(), rows.get(deployment.host()).since()).max(Instant::compareTo).orElseThrow();
            if ("application".equals(b.profile) && "seckill".equals(b.job)) {
                for (var metric : PrometheusMetrics.Metric.values())
                    entries.put(metric.name(), new Entry(metric.name(),"",metric.name()));
            } else config.profiles.get(b.profile).forEach(e -> entries.put(e.id,e));
        }

        public Instant start() { return start; }
        Binding binding() { return binding; }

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
            return read(metric,this.start);
        }

        PrometheusMetrics.Result read(String metric, Instant from) {
            Entry entry = entries.get(metric);
            if (!grant.getAsBoolean() || entry==null || from.isBefore(start) || !from.isBefore(end) || !authorized(binding,end))
                return new PrometheusMetrics.Result("INVALID_SCOPE","",List.of());
            if (entry.series.isEmpty())
                return client.scopedQuery(PrometheusMetrics.Metric.valueOf(metric),binding.job,binding.instance,binding.environment,from,end);
            String query = entry.series+"{environment=\""+binding.environment+"\",service=\""+binding.service
                    +"\",job=\""+binding.job+"\",instance=\""+binding.instance+"\"}";
            return client.fetch(query,from,end);
        }
    }
}
