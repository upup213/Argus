package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.HashMap;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.example.agent.aiops.SupervisorAiOpsRunner;
import org.example.agent.tool.*;
import org.example.asset.*;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;
import org.example.config.AlertingDatabaseConfiguration;
import org.example.config.DocumentChunkConfig;
import org.example.service.AiOpsService;
import org.example.service.ChatService;
import org.example.service.DocumentChunkService;
import org.example.service.RetrievalService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Replay through the webhook service, database and Supervisor using scripted model/telemetry. */
@EnabledIfEnvironmentVariable(named="ARGUS_REPLAY_JDBC",
        matches="jdbc:postgresql://localhost:[0-9]+/argus_replay_[a-z0-9_]+")
class AlertManualReplayTest {
    @Test void investigatesWithCurrentManualAndResolvesOriginalEvent() throws Exception {
        var json = new ObjectMapper().findAndRegisterModules();
        var source = new DriverManagerDataSource(System.getenv("ARGUS_REPLAY_JDBC"), "argustest", "");
        new AlertingDatabaseConfiguration().alertingSchemaInitializer(source).afterPropertiesSet();
        var jdbc = new JdbcTemplate(source);
        var transactions = new DataSourceTransactionManager(source);
        var transaction = new TransactionTemplate(transactions);
        var repository = new AlertEventRepository(jdbc, json, transactions);
        var chunker = new DocumentChunkService();
        ReflectionTestUtils.setField(chunker, "chunkConfig", new DocumentChunkConfig());
        var manuals = new ManualCatalog(source, chunker);
        var environment = "local-replay";
        transaction.executeWithoutResult(status -> {
            var old = manuals.draft(environment, "pool", "fixture",
                    new ManualCatalog.Draft("PoolFull", "PoolFull supersededMarker"));
            manuals.setActive(environment, "pool", "fixture", 0, old);
        });
        long current = transaction.execute(status -> {
            var draft = manuals.draft(environment, "pool", "fixture",
                    new ManualCatalog.Draft("PoolFull", "PoolFull currentManualMarker"));
            manuals.setActive(environment, "pool", "fixture", 1, draft);
            return draft;
        });
        var lookup = new AlertManualLookup(new AlertManualLookup.Settings(List.of(
                new AlertManualLookup.Binding("seckill", "replay-bound", environment))), manuals, json);
        var calls = new AtomicInteger();
        var fieldQueries = new java.util.concurrent.ConcurrentLinkedQueue<String>();
        var telemetry = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        telemetry.createContext("/api/v1/query_range", exchange -> {
            calls.incrementAndGet();
            String query = URLDecoder.decode(exchange.getRequestURI().getRawQuery(), StandardCharsets.UTF_8);
            boolean scoped = query.contains("&query=up{");
            if (scoped) fieldQueries.add(query.substring(query.indexOf("&query=") + 7));
            byte[] payload = """
                    {"status":"success","data":{"resultType":"matrix","result":[{"metric":{},"values":[[1797580740,"%s"]]}]}}
                    """.formatted(scoped ? "1" : "2").getBytes(StandardCharsets.UTF_8);
            try (exchange) {
                exchange.sendResponseHeaders(200, payload.length);
                exchange.getResponseBody().write(payload);
            }
        });
        telemetry.start();
        var meters = new SimpleMeterRegistry();
        try {
            var snapshots = mock(DatabaseSnapshots.class);
            when(snapshots.evidence(any())).thenReturn("");
            var chat = mock(ChatService.class);
            when(chat.getToolCallbacks()).thenReturn(new ToolCallback[0]);
            var metrics = new QueryMetricsTools();
            var provider = new PrometheusMetrics(json, "http://127.0.0.1:" + telemetry.getAddress().getPort(),
                    "replay-bound,replay-unbound");
            ReflectionTestUtils.setField(metrics, "metrics", provider);
            var docs = new InternalDocsTools(mock(RetrievalService.class));
            var runner = new SupervisorAiOpsRunner(chat, new DateTimeTools(), docs, metrics,
                    new StaticListableBeanFactory().getBeanProvider(QueryLogsTools.class), meters);
            var prompts = new ArrayList<String>();
            var decisions = new AtomicInteger();
            ChatModel model = prompt -> {
                prompts.add(prompt.getInstructions().toString());
                return new ChatResponse(List.of(new Generation(new AssistantMessage(
                        switch (decisions.getAndIncrement()) {
                            case 0 -> "PENDING";
                            case 1 -> "ACTIVE";
                            default -> "finish";
                        }))));
            };
            var executor = mock(ThreadPoolTaskExecutor.class);
            when(executor.getMaxPoolSize()).thenReturn(1);
            doAnswer(call -> { call.getArgument(0, Runnable.class).run(); return null; })
                    .when(executor).execute(any(Runnable.class));
            var worker = new AlertAnalysisWorker(mock(org.example.agent.tool.AssetMetricCatalog.class), snapshots, lookup, new IncidentService(jdbc, repository, json),
                    mock(AlertInvestigation.class), Optional.empty(), repository, new AiOpsService(runner),
                    chat, model, executor, json, meters, 3);
            var primaryCalls = new AtomicInteger();
            var standby = new ArrayList<String>();
            telemetry.createContext("/model", exchange -> {
                try (exchange) {
                    var request = json.readTree(exchange.getRequestBody());
                    if ("primary".equals(request.path("model").asText())) {
                        if (primaryCalls.incrementAndGet() > 1) {
                            exchange.sendResponseHeaders(401,-1);
                            return;
                        }
                    } else standby.add(request.toString());
                    prompts.add(request.toString());
                    var text = switch (decisions.getAndIncrement()) {
                        case 0 -> "PENDING";
                        case 1 -> "ACTIVE";
                        default -> "finish";
                    };
                    var payload = json.writeValueAsBytes(Map.of("choices",List.of(Map.of("message",Map.of("content",text)))));
                    exchange.sendResponseHeaders(200,payload.length);
                    exchange.getResponseBody().write(payload);
                }
            });
            String url = "http://127.0.0.1:" + telemetry.getAddress().getPort() + "/model";
            ReflectionTestUtils.setField(worker,"router",new AlertReportRouter(json,meters,url,"primary","fixture",
                    url,"standby","fixture","","",30));
            var webhook = new AlertmanagerWebhookService(snapshots, repository, meters, "fixture-token", true);
            for (var instance : List.of("replay-bound", "replay-unbound")) {
                boolean bound = instance.equals("replay-bound");
                String fingerprint = UUID.randomUUID().toString();
                var firing = transaction.execute(status -> webhook.accept("Bearer fixture-token",
                        delivery(instance, fingerprint, "firing")));
                var id = firing.eventIds().get(0);
                assertThat(firing.newEvents()).isEqualTo(1);
                assertThat(repository.findById(id).status()).isEqualTo("firing");
                prompts.clear();
                decisions.set(0);
                int before = calls.get();
                ReflectionTestUtils.setField(worker,"investigationFailover",bound);
                worker.dispatchNext();
                if (bound) {
                    assertThat(primaryCalls.get()).isEqualTo(2);
                    assertThat(standby).isNotEmpty();
                    assertThat(standby.get(0)).contains("PENDING");
                }
                var analyzed = repository.findById(id);
                assertThat(analyzed.analysisStatus()).isEqualTo("succeeded");
                assertThat(analyzed.analysisReport()).contains("## 结论", "metric=PENDING", "metric=ACTIVE")
                        .doesNotContain("currentManualMarker", "supersededMarker");
                assertThat(calls.get() - before).isEqualTo(2);
                assertThat(repository.steps(id).stream().filter(step -> step.stage().equals("managed-manual")))
                        .singleElement().satisfies(step -> {
                            assertThat(step.outcome()).isEqualTo(bound ? "found" : "unbound");
                            assertThat(step.detail()).isEqualTo(bound ? "env=local-replay refs=pool@" + current + "#0" : "");
                        });
                assertThat(String.join("\n", prompts)).doesNotContain("supersededMarker");
                if (bound) assertThat(String.join("\n", prompts)).contains("currentManualMarker");
                else assertThat(String.join("\n", prompts)).doesNotContain("currentManualMarker");
                if (bound) verifySharedInvestigation(id, environment, source, json, jdbc, transactions, repository,
                        provider, calls);
                var resolved = transaction.execute(status -> webhook.accept("Bearer fixture-token",
                        delivery(instance, fingerprint, "resolved")));
                assertThat(resolved.eventIds()).containsExactly(id);
                assertThat(resolved.newEvents()).isZero();
                var finalEvent = repository.findById(id);
                assertThat(finalEvent.status()).isEqualTo("resolved");
                assertThat(finalEvent.analysisReport()).isEqualTo(analyzed.analysisReport());
            }
            assertThat(fieldQueries).containsExactlyElementsOf(java.util.Collections.nCopies(3,
                    "up{job=\"seckill\",instance=\"replay-bound\",argus_env=\"local-replay\"}"));
            System.out.println("SHARED_INVESTIGATION_PASS");
        } finally {
            telemetry.stop(0);
            meters.close();
        }
    }

    private void verifySharedInvestigation(UUID id, String env, DriverManagerDataSource source, ObjectMapper json,
                                           JdbcTemplate jdbc, DataSourceTransactionManager tx,
                                           AlertEventRepository repository, PrometheusMetrics provider,
                                           AtomicInteger calls) throws Exception {
        var assets = new Assets(source, json);
        var grants = new HashMap<String, AssetApi.Grant>();
        grants.put("operator", new AssetApi.Grant("fixture", Set.of(env), false, true));
        grants.put("viewer", new AssetApi.Grant("fixture", Set.of(env), false, false));
        var request = new MockHttpServletRequest();
        request.addHeader("X-Asset-User", "operator");
        request.addHeader("X-Asset-Token", "fixture");
        var access = new AssetApi(assets, new AssetApi.Access(grants), request);
        var service = new DeploymentInvestigation(access, repository, json, provider, "ou_operator=operator,ou_viewer=viewer");
        var api = new InvestigationApi(access, service);
        var queue = new FeishuQueue(jdbc, new IncidentService(jdbc, repository, json), repository, service, json,
                tx, "oc_fixture", "ou_operator,ou_viewer,ou_unmapped", "", "");
        var host = new Assets.Asset("host", Assets.Kind.HOST, "Host", true, null, null, null, null, null);
        var svc = new Assets.Asset("pool", Assets.Kind.SERVICE, "Pool", true, Set.of(), null, null, null, null);
        var binding = new Assets.Labels("seckill", "replay-bound", null);
        var primary = new Assets.Asset("primary", Assets.Kind.DEPLOYMENT, "Primary", true, null, "host", "pool", binding, null);
        var secondary = new Assets.Asset("secondary", Assets.Kind.DEPLOYMENT, "Secondary", true, null, "host", "pool", binding, null);
        save(tx, assets, env, 0, host);
        save(tx, assets, env, 0, svc);
        long first = save(tx, assets, env, 0, primary);
        // The same job and instance can be present in a separate environment.
        for (var row : List.of(host, svc, primary)) save(tx, assets, "shadow", 0, row);
        var event = new InvestigationApi.Request(null, null, null, id, 10);
        var manual = new InvestigationApi.Request(env, "Pool", "primary", null, 10);
        int before = calls.get();
        var fromEvent = api.investigate(event);
        assertThat(fromEvent.eventId()).isEqualTo(id);
        assertThat(fromEvent.status()).isEqualTo("OK");
        assertThat(api.investigate(manual).target()).isEqualTo(fromEvent.target());
        String mid = id + "-accepted";
        String cmd = "argus 排查 " + id;
        queue.handle("oc_fixture", "ou_operator", mid, cmd);
        queue.handle("oc_fixture", "ou_operator", mid, cmd);
        String reply = jdbc.queryForObject("select reply from feishu_outbox where dedup=?", String.class, "reply:" + mid);
        assertThat(reply).contains(id.toString(), fromEvent.answer());
        assertThat(calls.get() - before).isEqualTo(3);

        queue.handle("oc_other", "ou_operator", id + "-wrong-chat", cmd);
        queue.handle("oc_fixture", "ou_viewer", id + "-no-grant", cmd);
        queue.handle("oc_fixture", "ou_unmapped", id + "-no-mapping", cmd);
        assertThat(jdbc.queryForObject("select outcome from feishu_actions where message_id=?", String.class,
                id + "-wrong-chat")).isEqualTo("denied");
        for (String suffix : List.of("-no-grant", "-no-mapping"))
            assertThat(jdbc.queryForObject("select outcome from feishu_actions where message_id=?", String.class,
                    id + suffix)).isEqualTo("rejected");
        org.junit.jupiter.api.Assertions.assertThrows(ResponseStatusException.class,
                () -> api.investigate(new InvestigationApi.Request("shadow", "Pool", "primary", null, 10)));
        var prepared = service.forManualEvent(access.chatAccess(), id, java.time.Duration.ofMinutes(10));
        grants.put("operator", new AssetApi.Grant("fixture", Set.of(env), false, false));
        org.junit.jupiter.api.Assertions.assertThrows(ResponseStatusException.class, () -> service.execute(prepared));
        grants.put("operator", new AssetApi.Grant("fixture", Set.of(env), false, true));
        long replica = save(tx, assets, env, 0, secondary);
        org.junit.jupiter.api.Assertions.assertThrows(ResponseStatusException.class, () -> api.investigate(event));
        org.junit.jupiter.api.Assertions.assertThrows(DeploymentInvestigation.Clarification.class, () -> service.execute(prepared));
        queue.handle("oc_fixture", "ou_operator", id + "-ambiguous", cmd);
        assertThat(jdbc.queryForObject("select outcome from feishu_actions where message_id=?", String.class,
                id + "-ambiguous")).isEqualTo("rejected");
        save(tx, assets, env, replica, new Assets.Asset("secondary", Assets.Kind.DEPLOYMENT, "Secondary",
                false, null, "host", "pool", binding, null));
        var changed = new Assets.Asset("primary", Assets.Kind.DEPLOYMENT, "Primary", true, null, "host", "pool",
                new Assets.Labels("seckill", "replay-unbound", null), null);
        save(tx, assets, env, first, changed);
        org.junit.jupiter.api.Assertions.assertThrows(DeploymentInvestigation.Clarification.class, () -> service.execute(prepared));
        assertThat(calls.get() - before).isEqualTo(3);
    }

    private long save(DataSourceTransactionManager tx, Assets assets, String env, long expected, Assets.Asset row) {
        return new TransactionTemplate(tx).execute(status -> {
            try { return assets.save(env, "fixture", expected, row); }
            catch (Exception e) { throw new IllegalStateException(e); }
        });
    }

    private AlertmanagerWebhook delivery(String instance, String fingerprint, String status) {
        var start = Instant.parse("2026-12-18T09:20:00Z");
        var alert = new AlertmanagerWebhook.Alert(status,
                Map.of("alertname", "PoolFull", "job", "seckill", "instance", instance, "environment", "local-replay"),
                Map.of("metric", "PENDING"), start.toString(),
                "resolved".equals(status) ? start.plusSeconds(60).toString() : null, fingerprint, null, null);
        return new AlertmanagerWebhook(status, List.of(alert), null, null, null, null);
    }
}
