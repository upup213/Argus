package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.agent.tool.PrometheusMetrics;
import org.example.asset.AssetApi;
import org.example.asset.Assets;
import org.example.asset.DeploymentInvestigation;
import org.example.common.RequestEvidence;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.*;

/** Exercises the packaged queue against the same private database and Prometheus as the HTTP app. */
public final class AllEntryFeishuProbe {
    public static void main(String[] args) throws Exception {
        var event = UUID.fromString(args[0]);
        var phase = args[1];
        if (!Set.of("positive", "ambiguous", "inactive").contains(phase)) throw new IllegalArgumentException();
        var source = new DriverManagerDataSource("jdbc:postgresql://fixture-db:5432/fixture", "fixture",
                System.getenv("ARGUS_FIXTURE_PASSWORD"));
        var db = new JdbcTemplate(source);
        var tx = new DataSourceTransactionManager(source);
        var json = new ObjectMapper().findAndRegisterModules();
        var events = new AlertEventRepository(db, json, tx);
        var assets = new Assets(source, json);
        var api = new AssetApi(assets, new AssetApi.Access(Map.of(
                "investigator", new AssetApi.Grant("unused", Set.of("lab"), false, true),
                "reader", new AssetApi.Grant("unused", Set.of("lab"), false, false))), null);
        var metrics = new PrometheusMetrics(json, "http://fixture-prom:9090", "redis-uat-1");
        var investigation = new DeploymentInvestigation(api, events, json, metrics,
                "ou_operator=investigator,ou_reader=reader");
        var queue = new FeishuQueue(db, new IncidentService(db, events, json), events, investigation, json,
                tx, "oc_joint", "ou_operator,ou_reader", "", "");
        var result = new ArrayList<Map<String,Object>>();
        if (phase.equals("positive")) {
            check(queue, db, result, event, "investigate", "排查", "ou_operator", "accepted", "抓取成功", 1);
            check(queue, db, result, event, "investigate-duplicate", "排查", "ou_operator", "accepted", "抓取成功", 0);
            check(queue, db, result, event, "review", "复盘", "ou_operator", "accepted", "主事件", 0);
            check(queue, db, result, event, "evidence", "证据", "ou_operator", "accepted", "分析完成", 0);
            check(queue, db, result, event, "denied", "排查", "ou_reader", "rejected", "请求未执行", 0);
            check(queue, db, result, event, "change-without-review-role", "确认", "ou_reader", "denied", "", 0);
        } else {
            check(queue, db, result, event, phase, "排查", "ou_operator", "rejected", "请求未执行", 0);
        }
        System.out.println("ALL_ENTRY_FEISHU_RESULT=" + json.writeValueAsString(result));
    }

    private static void check(FeishuQueue queue, JdbcTemplate db, List<Map<String,Object>> cases, UUID event,
                              String label, String operation, String actor, String expected, String snippet, int calls) {
        String msg = event + ":" + (label.equals("investigate-duplicate") ? "investigate" : label);
        UUID trace = UUID.randomUUID();
        RequestEvidence.alertAttempt(trace, 1, () -> {
            RequestEvidence.route("FEISHU_FIXTURE");
            queue.handle("oc_joint", actor, msg, "argus " + operation + " " + event + " 0 fixture");
        });
        String actual = db.queryForObject("select outcome from feishu_actions where message_id=? and event_id=?",
                String.class, msg, event);
        var rows = db.queryForList("select event_id,reply,sent_at from feishu_outbox where chat_id=? and dedup=?",
                "oc_joint", "reply:" + msg);
        if (!expected.equals(actual)) throw new AssertionError(label + " unexpected outcome " + actual);
        String body = "";
        if (expected.equals("denied")) {
            if (!rows.isEmpty()) throw new AssertionError("Denied action queued a reply");
        } else {
            if (rows.size() != 1 || rows.get(0).get("sent_at") != null) throw new AssertionError("Invalid outbox state");
            var row = rows.get(0);
            body = (String) row.get("reply");
            if (!body.contains(snippet) || (expected.equals("accepted") &&
                    (!event.equals(row.get("event_id")) || !body.contains(event.toString()))))
                throw new AssertionError(label + " unexpected reply " + body);
        }
        cases.add(Map.of("id", label, "eventId", event, "action", actual, "calls", calls,
                "traceId", "alert-" + trace + "-1", "reply", body));
    }
}
