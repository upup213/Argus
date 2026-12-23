package org.example.asset;

import org.example.common.RequestEvidence;
import org.slf4j.MDC;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import static org.example.asset.DeploymentInvestigation.Source;

/** Server-created execution constraints. Credentials and conversation text stay outside the task. */
public record OperationTask(Source source, String actor, String requestId, String session, UUID eventId,
                            Intent intent, String environment, String service, String deployment,
                            Instant start, Instant end) {
    public enum Scope { REGISTRY_DISABLE, MANUAL_READ, ASSET_READ, EVENT_READ, REVIEW_WRITE, PROMETHEUS_UP, DEPLOYMENT_HEALTH, DEPLOYMENT_EVIDENCE, NONE }
    public enum Intent {
        CONSULT(Scope.MANUAL_READ), ASSET(Scope.ASSET_READ), REVIEW(Scope.EVENT_READ),
        REVIEW_EDIT(Scope.REVIEW_WRITE), INVESTIGATE(Scope.PROMETHEUS_UP), STATUS(Scope.DEPLOYMENT_HEALTH), RCA(Scope.DEPLOYMENT_EVIDENCE), CHANGE(Scope.NONE), DISABLE(Scope.REGISTRY_DISABLE);
        private final Scope scope;
        Intent(Scope scope) { this.scope = scope; }
    }

    public OperationTask {
        Objects.requireNonNull(source);
        Objects.requireNonNull(intent);
        if (blank(requestId) || (blank(actor) && intent != Intent.CHANGE)) throw new IllegalArgumentException("Missing identity");
        if ((source == Source.FEISHU || source == Source.ALERT || intent == Intent.REVIEW || intent == Intent.REVIEW_EDIT)
                && eventId == null) throw new IllegalArgumentException("Missing event");
        if (intent == Intent.INVESTIGATE || intent == Intent.RCA || intent == Intent.STATUS) {
            if (intent != Intent.INVESTIGATE && source != Source.WEB) throw new IllegalArgumentException("Web only");
            if (intent == Intent.STATUS && eventId != null) throw new IllegalArgumentException("Status has no event");
            if (blank(environment) || blank(service) || blank(deployment) || start == null || end == null
                    || start.isAfter(end.minusSeconds(60)) || start.isBefore(end.minusSeconds(3600)))
                throw new IllegalArgumentException("Invalid deployment or time range");
        } else if (start != null || end != null || source == Source.MANUAL_API || source == Source.ALERT
                || (source == Source.FEISHU && intent != Intent.REVIEW && intent != Intent.REVIEW_EDIT)
                || (source != Source.FEISHU && intent == Intent.REVIEW_EDIT)) {
            throw new IllegalArgumentException("Invalid source or time range");
        }
    }

    private static boolean blank(String text) { return text == null || text.isBlank(); }
    public static String correlationId() {
        var evidence = RequestEvidence.capture();
        String id = evidence == null ? MDC.get("traceId") : evidence.requestId();
        return blank(id) ? UUID.randomUUID().toString() : id;
    }
    public static OperationTask web(String actor, String session, Intent intent, String env, String service,
                                    String deployment, UUID event) {
        return new OperationTask(Source.WEB, actor, correlationId(), session, event, intent, env, service, deployment, null, null);
    }
    public Scope scope() { return intent.scope; }
    public void require(Scope expected) {
        if (expected != scope()) throw new IllegalStateException("Operation outside task scope");
        var evidence = RequestEvidence.capture();
        if (evidence != null) {
            org.slf4j.LoggerFactory.getLogger(OperationTask.class).info(
                    "argus_task trace_id={} source={} intent={} scope={} request_bound={} actor_bound={} session_bound={} event_bound={} deployment_bound={} window_bound={}",
                    evidence.requestId(), source, intent, scope(), requestId.equals(evidence.requestId()), !blank(actor), !blank(session), eventId != null,
                    !blank(deployment), start != null);
        }
    }
    @Override public String toString() { return source + "/" + intent + "/" + scope(); }
}
