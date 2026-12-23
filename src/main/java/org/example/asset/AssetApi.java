package org.example.asset;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;

import static org.springframework.http.HttpStatus.FORBIDDEN;

@RestController
@RequestMapping("/api/assets")
@ConditionalOnProperty(name="alerting.enabled", havingValue="true")
@EnableConfigurationProperties(AssetApi.Access.class)
public class AssetApi {
    @ConfigurationProperties("argus.assets")
    public record Access(Map<String, Grant> users) {}
    public record Grant(String token, Set<String> environments, boolean writer, boolean investigate) {
        @org.springframework.boot.context.properties.bind.ConstructorBinding
        public Grant {}

        public Grant(String token, Set<String> environments, boolean writer) {
            this(token, environments, writer, false);
        }
    }
    record Scope(String actor, Set<String> environments) {}

    @org.springframework.beans.factory.annotation.Autowired(required=false)
    WorkspacePolicy policy;
    @org.springframework.beans.factory.annotation.Value("${argus.workspace.admins:}")
    String admins="";

    private boolean admin(String actor) {
        return Arrays.stream(admins.split(",")).map(String::strip).anyMatch(actor::equals);
    }

    public String requireAdmin() {
        var actor=authorize(null,false).actor();
        if(!admin(actor))throw new ResponseStatusException(FORBIDDEN);
        return actor;
    }

    public String requireWriter(String env) {return authorize(env,true).actor();}

    private Grant effective(String actor) {
        Grant base=actor==null||access.users()==null?null:access.users().get(actor);
        if(base==null || base.environments()==null || policy==null || admin(actor))return base;
        return policy.restrict(actor,base);
    }

    @GetMapping("/users")
    public List<Map<String,Object>> users() {
        requireAdmin();
        return access.users().entrySet().stream().filter(x->!admin(x.getKey()))
                .sorted(Map.Entry.comparingByKey()).map(x->{
                    var ceiling=WorkspacePolicy.ceiling(x.getValue());
                    return Map.<String,Object>of("actor",x.getKey(),"ceiling",ceiling,
                        "policy",policy.current("access",x.getKey(),WorkspacePolicy.Rights.class,ceiling));
                }).toList();
    }

    @PutMapping("/users/{actor}")
    public void adjust(@PathVariable String actor,@RequestBody WorkspacePolicy.Revision<WorkspacePolicy.Rights> change) {
        String by=requireAdmin();
        var base=access.users().get(actor);
        var r=change.value();
        if(base==null||admin(actor)||r==null||r.environments()==null||!base.environments().containsAll(r.environments())
                ||(r.enabled()&&r.environments().isEmpty())||(r.writer()&&!base.writer())||(r.investigate()&&!base.investigate()))
            throw new ResponseStatusException(FORBIDDEN);
        policy.save("access",actor,by,change.revision(),r);
    }

    private final Assets assets;
    private final Access access;
    private final HttpServletRequest request;

    public AssetApi(Assets assets, Access access, HttpServletRequest request) {
        this.assets = assets;
        this.access = access;
        this.request = request;
    }

    Scope authorize(String env, boolean write) {
        String selected = request.getHeader("X-Asset-Environment");
        if (selected != null) {
            if (env != null && !selected.equals(env)) throw new ResponseStatusException(FORBIDDEN);
            env = selected;
        }
        String actor = request.getHeader("X-Asset-User");
        String token = request.getHeader("X-Asset-Token");
        Grant g = actor==null || access.users()==null?null:access.users().get(actor);
        if (g == null || token == null || token.isBlank() || g.token == null ||
                !MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8), g.token.getBytes(StandardCharsets.UTF_8))
                )throw new ResponseStatusException(FORBIDDEN);
        g=effective(actor);
        if(g==null || (write && !g.writer) || g.environments == null || g.environments.isEmpty()
                || (env != null && !g.environments.contains(env))) throw new ResponseStatusException(FORBIDDEN);
        return new Scope(actor, env == null ? g.environments : Set.of(env));
    }

    /** Capture permissions on the incoming request thread before invoking the tool asynchronously. */
    public ErrorCodeTool errorCodeTool() {
        return new ErrorCodeTool(assets, authorize(null, false).environments());
    }

    @GetMapping("/profile")
    public Map<String,Object> profile(@org.springframework.beans.factory.annotation.Value("${rag.model:}") String model) {
        var scope = authorize(null, false);
        var grant = effective(scope.actor());
        return Map.of("environments", new TreeSet<>(scope.environments()), "writer", grant.writer(),
                "investigate", grant.investigate(), "admin",admin(scope.actor()), "model", model);
    }

    @GetMapping
    public Map<String, Assets.Version> list(@RequestParam String env, @RequestParam(required=false) Instant at) {
        authorize(env, false);
        return assets.list(env, at);
    }

    @PutMapping
    public long save(@RequestParam String env, @RequestParam long expected, @RequestBody Assets.Asset asset)
            throws Exception {
        return assets.save(env, authorize(env, true).actor, expected, asset);
    }

    @GetMapping("/dependencies")
    public List<Assets.Dependency> dependencies(@RequestParam String env, @RequestParam String service,
                                               @RequestParam(required=false) Instant at) {
        authorize(env, false);
        return assets.dependencies(env, service, at);
    }

    @PutMapping("/{deployment}/error-dictionary")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void importErrors(@RequestParam String env, @PathVariable String deployment, @RequestParam long revision,
                             @RequestBody Assets.ErrorDictionary dictionary) {
        assets.importErrors(env, deployment, authorize(env, true).actor, revision, dictionary);
    }

    @GetMapping("/{deployment}/error-codes/{code}")
    public Assets.ErrorLookup lookupError(@RequestParam String env, @PathVariable String deployment,
                                         @PathVariable int code, @RequestParam(required=false) Instant at) {
        authorize(env, false);
        return assets.lookupError(env, deployment, at, code);
    }

    public record ErrorRevocationRequest(String reason) {}

    @PostMapping("/{deployment}/error-dictionary/revoke")
    public Assets.ErrorRevocation revokeErrors(@RequestParam String env, @PathVariable String deployment,
                                               @RequestParam long revision, @RequestBody ErrorRevocationRequest body) {
        return assets.revokeErrors(env, deployment, revision, authorize(env, true).actor, body.reason());
    }

    @PostMapping("/{deployment}/error-sync")
    @ResponseStatus(org.springframework.http.HttpStatus.ACCEPTED)
    public UUID submitErrors(@RequestParam String env, @PathVariable String deployment,
                             @RequestBody Assets.ErrorSync sync) {
        return assets.submitErrors(env, deployment, authorize(env, true).actor, sync);
    }

    @GetMapping("/{deployment}/error-sync")
    public List<Assets.ErrorCandidate> errorCandidates(@RequestParam String env, @PathVariable String deployment) {
        authorize(env, true);
        return assets.errorCandidates(env, deployment);
    }

    @PostMapping("/error-sync/{id}/review")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void reviewErrors(@RequestParam String env, @PathVariable UUID id, @RequestParam boolean approve) {
        assets.reviewErrors(env, id, authorize(env, true).actor, approve);
    }

    @GetMapping("/candidates")
    public List<Assets.Candidate> candidates(@RequestParam String env) {
        authorize(env, true);
        return assets.candidates(env);
    }

    @PostMapping("/candidates")
    public UUID submit(@RequestParam String env, @RequestBody Assets.Draft draft) throws Exception {
        return assets.submit(env, authorize(env, true).actor, draft);
    }

    @GetMapping("/history/{id}")
    public List<Assets.History> history(@RequestParam String env, @PathVariable String id,
                                       @RequestParam(required=false) Long before) {
        authorize(env, true);
        return assets.history(env, id, before);
    }

    @PostMapping("/history/{id}/restore-candidate")
    public UUID restore(@RequestParam String env, @PathVariable String id, @RequestParam long revision) throws Exception {
        var scope = authorize(env, true);
        return assets.submit(env, scope.actor, assets.restoreDraft(env, id, revision));
    }

    @PostMapping("/imports/preview")
    public AssetImports.Preview preview(@RequestParam String env, @RequestBody AssetImports.Snapshot snapshot) {
        authorize(env, true);
        return AssetImports.preview(snapshot, assets.list(env, null));
    }

    @PostMapping("/candidates/batch")
    public List<UUID> submitBatch(@RequestParam String env, @RequestBody List<Assets.Draft> drafts) throws Exception {
        return assets.submitBatch(env, authorize(env, true).actor, drafts);
    }

    @PostMapping("/candidates/review-batch")
    public Map<UUID,Long> reviewBatch(@RequestParam String env, @RequestParam boolean approve,
                                      @RequestBody List<UUID> ids) throws Exception {
        return assets.reviewBatch(env, ids, authorize(env, true).actor, approve);
    }

    @PostMapping("/candidates/{id}/review")
    public Map<String,Object> review(@RequestParam String env, @PathVariable UUID id,
                                     @RequestParam boolean approve) throws Exception {
        Long revision = assets.review(env, id, authorize(env, true).actor, approve);
        return approve ? Map.of("decision","APPROVED","revision",revision) : Map.of("decision","REJECTED");
    }

    @GetMapping("/resolve")
    public Assets.Result resolve(@RequestParam String name, @RequestParam(required=false) String env,
                                 @RequestParam(required=false) Instant at) {
        return assets.resolve(authorize(env, false).environments, name, at);
    }

    public ChatAccess chatAccess() {
        return new ChatAccess(authorize(null, false).actor(), request.getHeader("X-Asset-Environment"));
    }

    // Used only with an administrator-configured channel identity mapping.
    ChatAccess mappedInvestigationAccess(String actor) {
        return new ChatAccess(actor, null);
    }

    /** Captures only a verified principal on the servlet thread. Scope is checked on every read. */
    public final class ChatAccess {
        private final String actor;
        private final String selected;
        private ChatAccess(String actor, String selected) { this.actor = actor; this.selected = selected; }
        public String actor() { return actor; }

        private Set<String> scope(String env, boolean investigate) {
            if (selected != null) {
                if (env != null && !selected.equals(env)) throw new ResponseStatusException(FORBIDDEN);
                env = selected;
            }
            var grant = effective(actor);
            if (grant == null || grant.environments() == null || grant.environments().isEmpty()
                    || (env != null && !grant.environments().contains(env))
                    || (investigate && (env == null || !grant.investigate()))) throw new ResponseStatusException(FORBIDDEN);
            return env == null ? Set.copyOf(grant.environments()) : Set.of(env);
        }

        public String writerEnvironment(String env) {
            var allowed = scope(env, false);
            var grant = effective(actor);
            if (allowed.size() != 1 || grant == null || !grant.writer())
                throw new ResponseStatusException(FORBIDDEN);
            return allowed.iterator().next();
        }

        public String readEnvironment(String requested) {
            String env = requested != null ? requested : selected;
            if (env == null) {
                var allowed = scope(null, false);
                if (allowed.size() != 1) throw new ResponseStatusException(FORBIDDEN);
                env = allowed.iterator().next();
            }
            scope(env, false);
            return env;
        }

        public String investigationEnvironment(String requested) {
            String env=readEnvironment(requested);
            scope(env,true);
            return env;
        }

        public void requireEnvironmentRead(String env) {
            if (!Assets.validId(env)) throw new ResponseStatusException(FORBIDDEN);
            scope(env, false);
        }

        public Assets.Result find(String name, String env, boolean investigate) {
            return assets.resolve(scope(env, investigate), name, null);
        }

        public Assets.Match pinned(String env, String service, String deployment, boolean investigate) {
            scope(env, investigate);
            return activeDeployment(env, assets.list(env, null), service, deployment);
        }

        List<Assets.Match> byPrometheusBinding(String env, String job, String instance) {
            scope(env, true);
            if (job.isBlank() || instance.isBlank()) return List.of();
            var rows = assets.list(env, null);
            return rows.values().stream().map(Assets.Version::asset)
                    .filter(d -> d.kind() == Assets.Kind.DEPLOYMENT && d.service() != null && d.prometheus() != null
                            && job.equals(d.prometheus().job()) && instance.equals(d.prometheus().instance()))
                    .map(d -> activeDeployment(env, rows, d.service(), d.id())).filter(Objects::nonNull).toList();
        }

        private Assets.Match activeDeployment(String env, Map<String, Assets.Version> rows, String service, String deployment) {
            var serviceRow = rows.get(service);
            var deploymentRow = rows.get(deployment);
            if (serviceRow == null || deploymentRow == null) return null;
            var s = serviceRow.asset();
            var d = deploymentRow.asset();
            if (!s.active() || !d.active() || s.kind() != Assets.Kind.SERVICE || d.kind() != Assets.Kind.DEPLOYMENT
                    || !service.equals(d.service()) || d.host() == null) return null;
            var host = rows.get(d.host());
            if (host == null || !host.asset().active()) return null;
            return new Assets.Match(env, s, d, host.asset(), List.of());
        }
    }

    /** Live telemetry requires a separate opt-in on top of environment read access. */
    public Assets.Result resolveForInvestigation(String name, String environment) {
        return chatAccess().find(name, environment, true);
    }

    @org.springframework.ai.tool.annotation.Tool(name="resolveDeployment", description="按服务名称或别名只读查询当前用户可见的部署和观测标签")
    public String answer(String name) {
        return formatDeployment(resolve(name, null, null));
    }

    public String formatDeployment(Assets.Result result) {
        return switch (result.status()) {
            case "UNKNOWN" -> "可见范围内未找到该服务。";
            case "NO_DEPLOYMENT" -> "未登记有效部署。";
            case "AMBIGUOUS" -> "请指定环境和服务：" + String.join("、", result.candidates());
            default -> String.join("\n", result.deployments().stream().map(m ->
                    m.environment() + " / " + m.service().name() + " / " + m.deployment().id()
                    + " 部署在 " + m.host().name() + " (" + m.host().id() + ")"
                    + labels("Prometheus", m.deployment().prometheus())
                    + labels("Loki", m.deployment().loki())).toList());
        };
    }

    private String labels(String source, Assets.Labels l) {
        return "，" + source + (l == null ? " 未绑定" : " job=" + l.job() + " instance=" + l.instance()
                + (l.serviceName() == null ? "" : " service_name=" + l.serviceName()));
    }
}
