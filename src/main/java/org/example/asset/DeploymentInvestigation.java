package org.example.asset;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.agent.tool.PrometheusMetrics;
import org.example.alert.AlertEventRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

import static org.springframework.http.HttpStatus.*;

/** Resolves and executes a single read-only availability check. Never registers agent tools. */
@Service
@ConditionalOnProperty(name="alerting.enabled", havingValue="true")
public class DeploymentInvestigation {
    public enum Source { WEB, MANUAL_API, FEISHU, ALERT }
    public enum Scope { PROMETHEUS_UP }
    public record Target(String environment, String service, String deployment) {}

    public final class Task {
        private final AssetApi.ChatAccess access;
        private final OperationTask operation;
        private final Assets.Labels labels;

        private Task(AssetApi.ChatAccess access, Source source, String session, Assets.Match match,
                     Duration window, UUID eventId, Instant end) {
            this.access = access;
            this.labels = match.deployment().prometheus();
            operation = new OperationTask(source, access.actor(), OperationTask.correlationId(), session, eventId,
                    OperationTask.Intent.INVESTIGATE, match.environment(), match.service().id(), match.deployment().id(),
                    end.minus(window), end);
        }

        public OperationTask operation() { return operation; }
        public String actor() { return operation.actor(); }
        public Source source() { return operation.source(); }
        public String session() { return operation.session(); }
        public Target target() { return new Target(operation.environment(), operation.service(), operation.deployment()); }
        public Scope scope() { return Scope.PROMETHEUS_UP; }
        public Instant start() { return operation.start(); }
        public Instant end() { return operation.end(); }
        public UUID eventId() { return operation.eventId(); }
    }

    public record Result(Source source, Scope scope, Target target, UUID eventId, Instant start, Instant end,
                         String status, long successful, int samples, String answer) {}
    public record Observation(Result result, Assets.Match match) {}

    public static final class Clarification extends RuntimeException {
        Clarification(String message) { super(message); }
    }

    private final AssetApi assets;
    private final AlertEventRepository events;
    private final ObjectMapper json;
    private final PrometheusMetrics metrics;
    private final Map<String,String> feishuActors;

    public DeploymentInvestigation(AssetApi assets, AlertEventRepository events, ObjectMapper json,
                                   PrometheusMetrics metrics, @Value("${feishu.investigation-actors:}") String mapping) {
        this.assets = assets;
        this.events = events;
        this.json = json;
        this.metrics = metrics;
        var actors = new HashMap<String,String>();
        if (!mapping.isBlank()) for (String entry : mapping.split(",", -1)) {
            String[] pair = entry.strip().split("=", -1);
            if (pair.length != 2 || !pair[0].matches("ou_[A-Za-z0-9_-]{1,128}") || !Assets.validId(pair[1])
                    || actors.putIfAbsent(pair[0], pair[1]) != null)
                throw new IllegalArgumentException("Invalid Feishu investigation actor mapping");
        }
        this.feishuActors = Map.copyOf(actors);
    }

    public Task forName(AssetApi.ChatAccess access, Source source, String session, String name,
                        String environment, String deployment, Duration window) {
        if (name == null || name.isBlank()) throw new Clarification("请提供服务名。");
        var result = access.find(name, environment, true);
        if ("AMBIGUOUS".equals(result.status())) throw new Clarification("请提供唯一的服务名。");
        return task(access, source, session, result.deployments().stream().filter(m -> deployment == null
                || m.deployment().id().equals(deployment)).toList(), window, null);
    }

    /** Returns null when the previous target no longer describes an active deployment. */
    public Task forWebFocus(AssetApi.ChatAccess access, String session, Target target, Duration window) {
        var match = access.pinned(target.environment(), target.service(), target.deployment(), true);
        return match == null ? null : task(access, Source.WEB, session, List.of(match), window, null);
    }

    public Task forManualEvent(AssetApi.ChatAccess access, UUID eventId, Duration window) {
        return forEvent(access, Source.MANUAL_API, null, eventId, window);
    }

    /** Used by the authenticated webhook's durable worker, never with a caller-supplied actor. */
    public Task forAlert(AlertEventRepository.AlertAnalysisClaim claim, String configuredActor) {
        if (!Assets.validId(configuredActor)) throw new ResponseStatusException(FORBIDDEN);
        var access = assets.mappedInvestigationAccess(configuredActor);
        var binding = eventBinding(claim.labelsJson());
        var event = events.findById(claim.id());
        if (event == null || !"firing".equals(event.status()) || !claim.startsAt().equals(event.startsAt())
                || !binding.equals(eventBinding(event.labelsJson()))) throw new ResponseStatusException(FORBIDDEN);
        return task(access, Source.ALERT, null, access.byPrometheusBinding(binding.environment(), binding.job(), binding.instance()),
                Duration.ofMinutes(15), claim.id(), claim.startsAt());
    }

    /** The queue calls this only after verifying chat and sender permissions on the Feishu message. */
    public Result inspectFeishu(String openId, String chat, UUID eventId) {
        String actor = feishuActors.get(openId);
        if (actor == null) throw new ResponseStatusException(FORBIDDEN);
        return execute(forEvent(assets.mappedInvestigationAccess(actor), Source.FEISHU, chat,
                eventId, Duration.ofMinutes(10))).result();
    }

    private Task forEvent(AssetApi.ChatAccess access, Source source, String session, UUID id, Duration window) {
        return task(access, source, session, eventMatches(access, id), window, id);
    }

    private List<Assets.Match> eventMatches(AssetApi.ChatAccess access, UUID id) {
        var e = events.findById(id);
        if (e == null) throw new ResponseStatusException(FORBIDDEN);
        var binding = eventBinding(e.labelsJson());
        return access.byPrometheusBinding(binding.environment(), binding.job(), binding.instance());
    }

    private record EventBinding(String environment, String job, String instance) {}

    private EventBinding eventBinding(String storedLabels) {
        JsonNode labels;
        try { labels = json.readTree(storedLabels); }
        catch (Exception ex) { throw new ResponseStatusException(FORBIDDEN); }
        if (labels == null || !labels.isObject()) throw new ResponseStatusException(FORBIDDEN);
        String environment = labels.path("environment").asText("");
        String envLabel = labels.path("argus_env").asText("");
        if (environment.isEmpty()) environment = envLabel;
        if (!Assets.validId(environment) || (!envLabel.isEmpty() && !envLabel.equals(environment)))
            throw new ResponseStatusException(FORBIDDEN);
        String job = labels.path("job").asText("");
        String instance = labels.path("instance").asText("");
        return new EventBinding(environment, job, instance);
    }

    private Task task(AssetApi.ChatAccess access, Source source, String session, List<Assets.Match> matches,
                      Duration window, UUID eventId) {
        return task(access, source, session, matches, window, eventId, Instant.now());
    }

    private Task task(AssetApi.ChatAccess access, Source source, String session, List<Assets.Match> matches,
                      Duration window, UUID eventId, Instant end) {
        if (window == null || window.compareTo(Duration.ofMinutes(1)) < 0 || window.compareTo(Duration.ofHours(1)) > 0)
            throw new Clarification("请指定 1 至 60 分钟的查询时间窗。");
        if (matches.isEmpty()) throw new Clarification("可见范围内未找到有效部署。");
        if (matches.size() != 1) throw new Clarification("请指定部署：" + String.join("、",
                matches.stream().map(m -> m.deployment().id()).toList()));
        var match = matches.get(0);
        if (match.deployment().prometheus() == null) throw new Clarification("该部署未绑定 Prometheus。");
        return new Task(access, source, session, match, window, eventId, end);
    }

    public Assets.Match authorize(Task task) {
        var t = task.target();
        var match = task.access.pinned(t.environment(), t.service(), t.deployment(), true);
        if (match == null || !task.labels.equals(match.deployment().prometheus()))
            throw new Clarification("部署或监控绑定已变更。请重新发起调查。");
        if (task.eventId() != null) {
            List<Assets.Match> current;
            if (task.source() == Source.ALERT) {
                var event = events.findById(task.eventId());
                var expected = new EventBinding(t.environment(), task.labels.job(), task.labels.instance());
                if (event == null || !"firing".equals(event.status()) || !task.end().equals(event.startsAt())
                        || !expected.equals(eventBinding(event.labelsJson()))) throw new ResponseStatusException(FORBIDDEN);
                current = task.access.byPrometheusBinding(t.environment(), task.labels.job(), task.labels.instance());
            } else current = eventMatches(task.access, task.eventId());
            if (current.size() != 1 || !t.environment().equals(current.get(0).environment())
                    || !t.deployment().equals(current.get(0).deployment().id())
                    || !task.labels.equals(current.get(0).deployment().prometheus()))
                throw new Clarification("事件未关联唯一有效部署。");
        }
        return match;
    }

    public Observation execute(Task task) {
        task.operation.require(OperationTask.Scope.PROMETHEUS_UP);
        var match = authorize(task);
        var t = task.target();
        var data = metrics.deploymentAvailability(t.environment(), task.labels.job(), task.labels.instance(), task.start(), task.end());
        String description = "%s / %s / %s 最近 %d 分钟的 Prometheus 抓取状态".formatted(t.environment(),
                match.service().name(), t.deployment(), Duration.between(task.start(), task.end()).toMinutes());
        String status = data.status();
        int samples = 0;
        long up = 0;
        String answer;
        if (!"OK".equals(status)) answer = description + "无可用数据（" + status + "）。";
        else if (data.samples().isEmpty() || data.samples().stream().anyMatch(p -> p.value() != 0 && p.value() != 1)) {
            status = "INVALID_SAMPLES";
            answer = description + "返回了异常的样本。";
        } else {
            samples = data.samples().size();
            up = data.samples().stream().filter(p -> p.value() == 1).count();
            answer = description + "：" + up + "/" + samples + " 个样本抓取成功。抓取状态仅表示监控可达性。";
        }
        return new Observation(new Result(task.source(), task.scope(), t, task.eventId(), task.start(), task.end(),
                status, up, samples, answer), match);
    }
}
