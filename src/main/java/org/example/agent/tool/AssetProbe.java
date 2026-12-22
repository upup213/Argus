package org.example.agent.tool;

import org.example.asset.Assets;
import org.springframework.ai.tool.annotation.Tool;
import java.time.Instant;
import java.util.*;
import java.util.function.*;
import org.example.agent.tool.AssetMetricCatalog.*;

/** Per-alert capabilities. Only action identifiers cross the planner boundary. */
public final class AssetProbe {
    private record Action(Binding target, String edge, String metric, Instant start, Assets.Labels stream) {}
    public record Evidence(String status, String summary) {}
    private final Map<String,Action> actions = new LinkedHashMap<>();
    private final Map<String,String> choices = new LinkedHashMap<>();
    private final Policy policy;
    private final Instant end;
    private final Assets assets;
    private final Predicate<Binding> authorized;
    private final Function<Binding,Bound> bind;
    private final Optional<LogQueryProvider> logs;
    private final Set<String> used = new HashSet<>();
    private final Instant start;
    private int remaining = 2;

    AssetProbe(Policy policy, Instant end, Optional<LogQueryProvider> logs, Assets assets,
               Predicate<Binding> authorized, Function<Link,Binding> target, Function<Binding,Bound> bind) {
        this(policy,end,logs,assets,authorized,target,bind,end.minusSeconds(900));
    }

    AssetProbe(Policy policy, Instant end, Optional<LogQueryProvider> logs, Assets assets,
               Predicate<Binding> authorized, Function<Link,Binding> target, Function<Binding,Bound> bind, Instant earliest) {
        this.policy = policy;
        this.end = end;
        this.logs = logs;
        this.assets = assets;
        this.authorized = authorized;
        this.bind = bind;
        var source = policy.source();
        var rows = assets.list(source.environment(),end);
        var d = rows.get(source.deployment()).asset();
        start = Collections.max(List.of(earliest,rows.get(d.id()).since(),
                rows.get(d.host()).since(),rows.get(d.service()).since()));
        if (policy.logs()) addLog("logs",source,"",start,d.loki());
        int index = 0;
        for (Link link : policy.dependencies()) {
            String prefix = "dep"+(++index)+"_";
            Binding b = target.apply(link);
            if (!authorized.test(b)) continue;
            var edge = edge(b);
            if (edge == null) continue;
            var bound = bind.apply(b);
            Instant from = Collections.max(List.of(start,edge.since(),bound.start()));
            if (!from.isBefore(end)) continue;
            for (String metric : link.metrics()) {
                String id = prefix+metric;
                actions.put(id,new Action(b,edge.asset().id(),metric,from,null));
                choices.put(id,b.service()+" "+bound.listMetrics().get(metric));
            }
            if (link.logs()) addLog(prefix+"logs",b,edge.asset().id(),from,rows.get(b.deployment()).asset().loki());
        }
    }

    private void addLog(String id, Binding b, String edge, Instant from, Assets.Labels stream) {
        if (logs.isEmpty() || stream==null || stream.job()==null || stream.instance()==null
                || stream.serviceName()==null || !from.isBefore(end)) return;
        actions.put(id,new Action(b,edge,"",from,stream));
        choices.put(id,b.service()+" 错误日志");
    }

    private Assets.Version edge(Binding target) {
        Assets.Version match = null;
        for (Instant time : new Instant[]{end,null}) {
            var rows = assets.list(target.environment(),time);
            var edges = rows.values().stream().filter(v -> v.asset().active()
                    && v.asset().kind()==Assets.Kind.DEPENDENCY
                    && policy.source().service().equals(v.asset().service())
                    && target.service().equals(v.asset().targetService())).toList();
            long replicas = rows.values().stream().map(Assets.Version::asset).filter(a -> a.active()
                    && a.kind()==Assets.Kind.DEPLOYMENT && target.service().equals(a.service())).count();
            if (replicas!=1 || edges.size()!=1 || match!=null && !match.equals(edges.get(0))) return null;
            match = edges.get(0);
        }
        return match;
    }

    public Instant start() { return start; }
    public String source() { return policy.source().service(); }
    public Map<String,String> choices() { return Collections.unmodifiableMap(choices); }
    public boolean hasLogs() { return choices.containsKey("logs"); }

    @Tool(description="Collect an authorized direct dependency metric or a bounded error log summary.")
    public synchronized Evidence queryAssetEvidence(String operation) {
        Action action = actions.get(operation);
        if (action==null || !used.add(operation) || !authorized.test(policy.source())
                || !authorized.test(action.target())) return denied();
        Binding b = action.target();
        boolean local = action.edge().isEmpty();
        if (!local) {
            var current = edge(b);
            if (remaining<=0 || current==null || !current.asset().id().equals(action.edge())
                    || current.since().isAfter(action.start())) return denied();
            remaining--;
        }
        String where = b.service()+"/"+b.instance()+" "+action.start()+" 至 "+end+" ";
        if (action.stream()!=null) {
            var stream = action.stream();
            for (Instant time : new Instant[]{end,null}) {
                var matches = assets.list(b.environment(),time).values().stream().map(Assets.Version::asset)
                        .filter(a -> a.active() && a.kind()==Assets.Kind.DEPLOYMENT && stream.equals(a.loki())).toList();
                if (matches.size()!=1 || !matches.get(0).id().equals(b.deployment())) return denied();
            }
            String env = local && policy.legacyStream() ? "" : b.environment();
            var result = logs.orElseThrow().assetErrors(env,stream.job(),stream.instance(),stream.serviceName(),action.start(),end);
            long timeouts = result.entries().stream().filter(e -> e.message().toLowerCase(Locale.ROOT).contains("timeout")).count();
            return new Evidence(result.status(),where+"错误日志 "+result.status()+" 匹配样本="+result.entries().size()
                    +"（最多20条） 超时样本="+timeouts+"。无记录不代表正常。");
        }
        var result = bind.apply(b).read(action.metric(),action.start());
        var points = result.samples();
        var stats = points.stream().mapToDouble(PrometheusMetrics.Point::value).summaryStatistics();
        return new Evidence(result.status(),where+"metric="+action.metric()+" samples="+points.size()
                +(points.isEmpty() ? " 无有效数据" : " min="+stats.getMin()+" max="+stats.getMax()
                +" last="+points.get(points.size()-1).value()+" lastEpoch="+points.get(points.size()-1).epochSeconds()));
    }

    private Evidence denied() { return new Evidence("INVALID_SCOPE","授权失效或超出范围，未采集"); }
}
