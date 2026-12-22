package org.example.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.asset.AssetApi;
import org.example.asset.Assets;
import org.example.asset.OperationTask;
import org.example.common.RequestEvidence;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import javax.sql.DataSource;
import java.time.Instant;
import java.util.*;

@Service
@ConditionalOnProperty(name="alerting.enabled", havingValue="true")
public class RegistryDisable {
    public record Decision(UUID id, String action) {}
    public record Impact(String environment, String deployment, String service, String host, long revision,
                         long remaining, List<String> dependencies) {}
    public record Preview(UUID id, Instant expiresAt, Impact impact) {}
    private final JdbcTemplate db;
    private final Assets assets;
    private final WebFocus focus;
    private final ObjectMapper json;

    public RegistryDisable(DataSource source, Assets assets, WebFocus focus, ObjectMapper json) {
        this.db = new JdbcTemplate(source);
        this.assets = assets;
        this.focus = focus;
        this.json = json;
    }

    static Impact impact(String env, String id, Map<String, Assets.Version> rows) {
        var v = rows.get(id);
        if (v == null || !v.asset().active() || v.asset().kind()!=Assets.Kind.DEPLOYMENT) return null;
        var d = v.asset();
        if (!active(rows,d.service()) || !active(rows,d.host())) return null;
        var active = rows.values().stream().map(Assets.Version::asset).filter(Assets.Asset::active).toList();
        long remaining = active.stream().filter(a -> a.kind()==Assets.Kind.DEPLOYMENT && !a.id().equals(id)
                && d.service().equals(a.service()) && active(rows,a.host())).count();
        var links = active.stream().filter(a -> a.kind()==Assets.Kind.DEPENDENCY &&
                (d.service().equals(a.service()) || d.service().equals(a.targetService())))
                .map(a -> a.service()+" → "+a.targetService()).distinct().sorted().toList();
        return new Impact(env,id,d.service(),d.host(),v.revision(),remaining,links);
    }

    private static boolean active(Map<String, Assets.Version> rows, String id) {
        return rows.containsKey(id) && rows.get(id).asset().active();
    }

    private static void task(String actor, String session, Impact impact) {
        OperationTask.web(actor,session,OperationTask.Intent.DISABLE,impact.environment(),impact.service(),
                impact.deployment(),null).require(OperationTask.Scope.REGISTRY_DISABLE);
    }

    public Preview preview(AssetApi.ChatAccess access, String session, WebFocus.Snapshot snapshot,
                           String env, String id, String previousService) {
        env = access.writerEnvironment(env);
        var value = impact(env,id,assets.list(env,null));
        if (value==null || (previousService!=null && !previousService.equals(value.service()))
                || !focus.current(access.actor(),session,snapshot)) return null;
        task(access.actor(),session,value);
        var nonce = UUID.randomUUID();
        var expiry = db.queryForObject("""
                INSERT INTO web_registry_disable
                (id,actor,session_id,focus_version,environment,deployment,expected_revision,impact,preview_trace)
                VALUES (?,?,?,?,?,?,?,?::jsonb,?) RETURNING expires_at
                """, java.sql.Timestamp.class, nonce,access.actor(),session,snapshot.version(),env,id,value.revision(),
                json.valueToTree(value).toString(),OperationTask.correlationId());
        RequestEvidence.route("DISABLE_PREVIEW");
        return new Preview(nonce,expiry.toInstant(),value);
    }

    @Transactional(transactionManager="alertingTransactionManager", rollbackFor=Exception.class)
    public String decide(AssetApi.ChatAccess access, String session, Decision decision) {
        RequestEvidence.route("DISABLE_REJECTED");
        if (decision.id()==null || !("CONFIRM".equals(decision.action()) || "CANCEL".equals(decision.action())))
            return "无效的变更操作。";
        var found = db.queryForList("""
                SELECT environment,deployment,focus_version,impact::text AS snapshot,decision,applied_revision
                FROM web_registry_disable WHERE id=? AND actor=? AND session_id=? FOR UPDATE
                """,decision.id(),access.actor(),session);
        if (found.isEmpty()) return "找不到本会话可用的变更预览。";
        var row = found.get(0);
        String env = (String)row.get("environment");
        String id = (String)row.get("deployment");
        db.execute("LOCK TABLE workspace_policy IN SHARE MODE");
        try { access.writerEnvironment(env); }
        catch (ResponseStatusException denied) { return "请核对环境和资产写入权限。"; }
        if (row.get("decision")!=null) return "该预览已处理，未重复执行。结果为 " + row.get("decision");
        if (decision.action().equals("CANCEL"))
            return finish(decision.id(),"CANCELLED",null,"已取消，资产登记未变更。");

        db.execute("LOCK TABLE asset_revision IN SHARE ROW EXCLUSIVE MODE");
        var rows = assets.list(env,null);
        var value = impact(env,id,rows);
        var current = focus.read(access.actor(),session);
        if (!db.queryForObject("SELECT expires_at > clock_timestamp() FROM web_registry_disable WHERE id=?",
                Boolean.class,decision.id())) return finish(decision.id(),"EXPIRED",null,"预览已过期，请重新发起。");
        try {
            if (current==null || !current.version().equals(row.get("focus_version")) || value==null
                    || !value.equals(json.readValue((String)row.get("snapshot"),Impact.class)))
                return finish(decision.id(),"STALE",null,"会话目标或资产影响已变化，请重新预览。");
            task(access.actor(),session,value);
            var d = rows.get(id).asset();
            var disabled = new Assets.Asset(id,d.kind(),d.name(),false,d.aliases(),d.host(),d.service(),d.prometheus(),d.loki());
            long revision = assets.save(env,access.actor(),value.revision(),disabled);
            return finish(decision.id(),"APPLIED",revision,"已停用 "+env+"/"+id+" 的资产登记，版本 "+revision+"。实际服务未操作。");
        } catch (Exception failure) {
            throw new IllegalStateException("Registry confirmation failed",failure);
        }
    }

    private String finish(UUID id, String decision, Long revision, String text) {
        db.update("""
                UPDATE web_registry_disable SET decision=?,decision_trace=?,decided_at=clock_timestamp(),applied_revision=?
                WHERE id=?
                """,decision,OperationTask.correlationId(),revision,id);
        RequestEvidence.route("DISABLE_"+decision);
        return text;
    }
}
