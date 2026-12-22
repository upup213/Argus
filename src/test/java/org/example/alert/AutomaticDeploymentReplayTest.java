package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.example.agent.aiops.SupervisorAiOpsRunner;
import org.example.agent.tool.*;
import org.example.asset.*;
import org.example.config.AlertingDatabaseConfiguration;
import org.example.service.AiOpsService;
import org.example.service.ChatService;
import org.example.service.RetrievalService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@EnabledIfEnvironmentVariable(named="ARGUS_REPLAY_JDBC", matches="jdbc:postgresql://localhost:[0-9]+/argus_replay_[a-z0-9_]+")
class AutomaticDeploymentReplayTest {
    @Test void dispatchesOnlyAuthorizedDeploymentAndKeepsEvent() throws Exception {
        var json = new ObjectMapper().findAndRegisterModules();
        var source = new DriverManagerDataSource(System.getenv("ARGUS_REPLAY_JDBC"), "argustest", "");
        new AlertingDatabaseConfiguration().alertingSchemaInitializer(source).afterPropertiesSet();
        var jdbc = new JdbcTemplate(source);
        var tx = new DataSourceTransactionManager(source);
        var transaction = new TransactionTemplate(tx);
        var repository = new AlertEventRepository(jdbc, json, tx);
        var assets = new Assets(source, json);
        String env = "auto-lab";
        var grants = new HashMap<String, AssetApi.Grant>();
        grants.put("auto-worker", new AssetApi.Grant("unused", Set.of(env), false, true));
        var api = new AssetApi(assets, new AssetApi.Access(grants), new MockHttpServletRequest());
        var queries = new ConcurrentLinkedQueue<String>();
        var telemetry = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        telemetry.createContext("/api/v1/query_range", exchange -> {
            queries.add(URLDecoder.decode(exchange.getRequestURI().getRawQuery(), StandardCharsets.UTF_8));
            byte[] payload = """
                    {"status":"success","data":{"resultType":"matrix","result":[{"metric":{},"values":[[1797580740,"1"],[1797580755,"0"]]}]}}
                    """.getBytes(StandardCharsets.UTF_8);
            try (exchange) {
                exchange.sendResponseHeaders(200, payload.length);
                exchange.getResponseBody().write(payload);
            }
        });
        telemetry.start();
        var meters = new SimpleMeterRegistry();
        try {
            var metrics = new PrometheusMetrics(json, "http://127.0.0.1:" + telemetry.getAddress().getPort(), "auto-1");
            var deployment = new DeploymentInvestigation(api, repository, json, metrics, "");
            var snapshots = mock(DatabaseSnapshots.class);
            var legacy = mock(AlertInvestigation.class);
            var manuals = mock(AlertManualLookup.class);
            var chat = mock(ChatService.class);
            var legacyTools = mock(QueryMetricsTools.class);
            var logs = mock(LogQueryProvider.class);
            var runner = new SupervisorAiOpsRunner(chat, new DateTimeTools(),
                    new InternalDocsTools(mock(RetrievalService.class)), legacyTools,
                    new StaticListableBeanFactory().getBeanProvider(QueryLogsTools.class), meters);
            ChatModel noModel = prompt -> { throw new AssertionError("Scoped alert must not request a model"); };
            var executor = mock(ThreadPoolTaskExecutor.class);
            when(executor.getMaxPoolSize()).thenReturn(1);
            doAnswer(call -> { call.getArgument(0, Runnable.class).run(); return null; })
                    .when(executor).execute(any(Runnable.class));
            var worker = new AlertAnalysisWorker(mock(org.example.agent.tool.AssetMetricCatalog.class), snapshots, manuals, new IncidentService(jdbc, repository, json),
                    legacy, Optional.of(logs), repository, new AiOpsService(runner), chat, noModel, executor, json, meters, 3);
            ReflectionTestUtils.setField(worker, "deploymentScoped", true);
            ReflectionTestUtils.setField(worker, "investigationFailover", true);
            ReflectionTestUtils.setField(worker,"router",new AlertReportRouter(json,meters,"","","","","","","","",60));
            ReflectionTestUtils.setField(worker, "deploymentActor", "auto-worker");
            ReflectionTestUtils.setField(worker, "deploymentInvestigation", deployment);
            ReflectionTestUtils.setField(worker, "eventOnly", true);
            ReflectionTestUtils.setField(worker, "investigate", true);
            ReflectionTestUtils.setField(worker, "evidenceEnabled", true);
            var webhook = new AlertmanagerWebhookService(snapshots, repository, meters, "fixture-token", true);
            ReflectionTestUtils.setField(webhook, "deploymentScoped", true);
            var host = new Assets.Asset("host", Assets.Kind.HOST, "Host", true, null, null, null, null, null);
            var service = new Assets.Asset("svc", Assets.Kind.SERVICE, "Service", true, null, null, null, null, null);
            var labels = new Assets.Labels("seckill", "auto-1", null);
            var row = new Assets.Asset("primary", Assets.Kind.DEPLOYMENT, "Primary", true, null, "host", "svc", labels, null);
            for (var target : List.of(env, "auto-shadow"))
                for (var asset : List.of(host, service, row)) save(transaction, assets, target, asset);
            UUID positive = replay(transaction, webhook, worker, repository, Map.of("environment", env), true);
            assertThat(repository.steps(positive).stream().filter(s -> s.stage().equals("tools")))
                    .singleElement().satisfies(s -> assertThat(s.detail()).isEqualTo("availability=true logs=false database=false"));
            assertThat(queries).singleElement().satisfies(query -> assertThat(query)
                    .contains("start=2026-12-18T09:05:00Z", "end=2026-12-18T09:20:00Z",
                            "query=up{job=\"seckill\",instance=\"auto-1\",argus_env=\"auto-lab\"}"));
            replay(transaction, webhook, worker, repository, Map.of("environment", "auto-shadow"), false);
            replay(transaction, webhook, worker, repository, Map.of("environment", env, "argus_env", "auto-shadow"), false);
            replay(transaction, webhook, worker, repository, Map.of(), false);
            grants.put("auto-worker", new AssetApi.Grant("unused", Set.of(env), false, false));
            replay(transaction, webhook, worker, repository, Map.of("environment", env), false);
            grants.put("auto-worker", new AssetApi.Grant("unused", Set.of(env), false, true));
            save(transaction, assets, env, new Assets.Asset("replica", Assets.Kind.DEPLOYMENT, "Replica", true,
                    null, "host", "svc", labels, null));
            replay(transaction, webhook, worker, repository, Map.of("argus_env", env), false);
            assertThat(queries).hasSize(1);
            verifyNoInteractions(snapshots, legacy, manuals, chat, legacyTools, logs);
            System.out.println("AUTOMATIC_DEPLOYMENT_INVESTIGATION_PASS");
        } finally {
            telemetry.stop(0);
            meters.close();
        }
    }

    private void save(TransactionTemplate transaction, Assets assets, String env, Assets.Asset row) {
        transaction.executeWithoutResult(status -> {
            try { assets.save(env, "fixture", 0, row); }
            catch (Exception e) { throw new IllegalStateException(e); }
        });
    }

    private UUID replay(TransactionTemplate transaction, AlertmanagerWebhookService webhook, AlertAnalysisWorker worker,
                        AlertEventRepository repository, Map<String,String> environment, boolean allowed) {
        var labels = new HashMap<>(environment);
        labels.putAll(Map.of("alertname", "AutoReplay", "job", "seckill", "instance", "auto-1", "drill", "true"));
        var annotations = Map.of("snapshot", "database", "businessTraceId", "fixture", "description", "Untrusted fixture");
        String fingerprint = UUID.randomUUID().toString();
        String start = "2026-12-18T09:20:00Z";
        var firing = new AlertmanagerWebhook.Alert("firing", labels, annotations, start, null, fingerprint, null, null);
        var delivery = new AlertmanagerWebhook("firing", List.of(firing), null, null, null, null);
        var created = transaction.execute(status -> webhook.accept("Bearer fixture-token", delivery));
        UUID id = created.eventIds().get(0);
        assertThat(transaction.execute(status -> webhook.accept("Bearer fixture-token", delivery)).eventIds()).containsExactly(id);
        worker.dispatchNext();
        var analyzed = repository.findById(id);
        assertThat(analyzed.analysisStatus()).isEqualTo("succeeded");
        assertThat(analyzed.analysisReport()).contains(id.toString(), allowed ? "1/2 个样本" : "本轮未查询现场");
        assertThat(repository.steps(id).stream().filter(s -> s.stage().equals("deployment-scope")))
                .singleElement().satisfies(s -> assertThat(s.outcome()).isEqualTo(allowed ? "admitted" : "denied"));
        var recovery = new AlertmanagerWebhook.Alert("resolved", labels, annotations, start,
                "2026-12-18T09:21:00Z", fingerprint, null, null);
        var resolved = transaction.execute(status -> webhook.accept("Bearer fixture-token",
                new AlertmanagerWebhook("resolved", List.of(recovery), null, null, null, null)));
        assertThat(resolved.eventIds()).containsExactly(id);
        var recovered = repository.findById(id);
        assertThat(recovered.status()).isEqualTo("resolved");
        assertThat(recovered.analysisReport()).isEqualTo(analyzed.analysisReport());
        return id;
    }
}
