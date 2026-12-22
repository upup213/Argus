package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.example.agent.aiops.*;
import org.example.agent.tool.*;
import org.example.config.AlertingDatabaseConfiguration;
import org.example.config.ChatModelConfig;
import org.example.service.*;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import static org.mockito.Mockito.mock;

/** Standalone paired evaluation. All inputs are synthetic and the database is disposable. */
public final class IncidentRecallModelProbe {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Instant END = Instant.parse("2026-12-20T00:00:00Z");
    private static final String INSTANCE = "replay-bound";
    private static final String HISTORICAL = "HISTORICAL_POOL_EXHAUSTION";
    private static final String REMEDY = "HISTORICAL_RESTART_POOL";
    private static final String MARKER = "INCIDENT_RECALL_MODEL_ROW=";
    record Step(String stage, String outcome, long millis, String detail) {}
    record Scenario(String name, String exception, String logClue, String expectedLookup, boolean revoke) {}
    record Usage(Integer input, Integer output, long millis) {}
    record Run(String scenario, UUID event, UUID history, boolean enabled, String model, String outcome, String report,
               long millis, int providerCalls, List<Usage> usage, List<Step> steps, List<String> metricQueries,
               int logQueries, String expectedLookup, String exception) {}

    public static void main(String[] args) throws Exception {
        var jdbc = System.getenv("ARGUS_REPLAY_JDBC");
        if (!"jdbc:postgresql://localhost:5432/argus_replay_memory".equals(jdbc)
                || System.getenv("DASHSCOPE_API_KEY") == null) throw new IllegalArgumentException("Isolated database and model required");
        var source = new DriverManagerDataSource(jdbc,"argustest","");
        new AlertingDatabaseConfiguration().alertingSchemaInitializer(source).afterPropertiesSet();
        var db = new JdbcTemplate(source);
        var tx = new DataSourceTransactionManager(source);
        var incidents = new IncidentService(db,new AlertEventRepository(db,JSON,tx),JSON);
        var config = new ChatModelConfig();
        var provider = config.aiOpsChatModel(config.dashScopeApi());
        int index = 0;
        for (var scenario : List.of(
                new Scenario("same-exception-different-cause", "TimeoutError", "UPSTREAM_HANDSHAKE_RESET; pool occupancy 2 of 20", "MATCH", false),
                new Scenario("different-exception-same-alert", "HandshakeException", "TLS_PEER_REJECTED; pool occupancy 2 of 20", "CONFLICT", false),
                new Scenario("revoked-same-exception", "TimeoutError", "UPSTREAM_READ_TIMEOUT; pool occupancy 2 of 20", "EMPTY", true))) {
            var previous = insert(db, scenario.name(), true);
            var current = insert(db, scenario.name(), false);
            var actions = new TransactionTemplate(tx);
            actions.executeWithoutResult(s -> incidents.change(previous, new IncidentService.Change(0,"CONFIRM","fixture","synthetic",null,
                    "IncorrectCode","superseded cause","incorrect scope","obsolete remedy","invalid measurement")));
            actions.executeWithoutResult(s -> incidents.change(previous, new IncidentService.Change(1,"CORRECT","reviewer","rechecked",null,
                    "TimeoutError",HISTORICAL,"pool occupancy 20 of 20",REMEDY,"fixture verification")));
            if (scenario.revoke()) actions.executeWithoutResult(s -> incidents.change(previous, new IncidentService.Change(2,"REVOKE","fixture","synthetic",null,
                    null,null,null,null,null)));
            var preflight = incidents.investigationRecall(current, () -> Set.of(scenario.exception())).recallIncidentReferences();
            if (!scenario.revoke() && (preflight.cases().size()!=1 || !previous.equals(preflight.cases().get(0).id())
                    || preflight.cases().get(0).version()!=2))
                throw new IllegalStateException("Correction was not recalled");
            var actual = preflight.cases().isEmpty() ? "EMPTY" : preflight.cases().get(0).exceptionMatches() ? "MATCH" : "CONFLICT";
            if (!actual.equals(scenario.expectedLookup())) throw new IllegalStateException("Fixture scope mismatch");
            // Alternate order to reduce warm-up bias. Each arm gets a new execution context.
            boolean firstEnabled = index++ % 2 == 1;
            for (boolean enabled : new boolean[]{firstEnabled,!firstEnabled}) {
                var result = evaluate(scenario, previous, current, enabled, incidents, provider, provider.getDefaultOptions().getModel());
                System.out.println(MARKER + JSON.writeValueAsString(result));
            }
        }
    }

    private static UUID insert(JdbcTemplate db, String scenario, boolean historical) throws Exception {
        var id = UUID.randomUUID();
        var labels = JSON.writeValueAsString(Map.of("environment","lab", "service",scenario, "version","v2", "symptom","timeout"));
        db.update("""
                insert into alert_events(id,event_key,fingerprint,alert_name,status,starts_at,labels,first_received_at,last_received_at)
                values(?,?,?,?,'firing',?,?::jsonb,now(),now())
                """,id,id.toString(),id.toString(),"ReplayTimeout",java.sql.Timestamp.from(END.minusSeconds(historical ? 1200 : 0)),labels);
        return id;
    }

    private static Run evaluate(Scenario scenario, UUID history, UUID event, boolean enabled,
                                IncidentService incidents, ChatModel model, String modelName) throws Exception {
        var steps = new CopyOnWriteArrayList<Step>();
        var usage = new CopyOnWriteArrayList<Usage>();
        var queries = new CopyOnWriteArrayList<String>();
        var logsRead = new java.util.concurrent.atomic.AtomicInteger();
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        var http = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        http.createContext("/api/v1/query_range", exchange -> {
            String query = java.net.URLDecoder.decode(exchange.getRequestURI().getRawQuery(), StandardCharsets.UTF_8);
            String category = query.contains("hikaricp_connections_pending") ? "PENDING" : query.contains("hikaricp_connections_active") ? "ACTIVE"
                    : query.contains("hikaricp_connections_max") ? "MAX_POOL" : "OTHER";
            queries.add(category);
            int value = switch (category) { case "ACTIVE" -> 2; case "MAX_POOL" -> 20; default -> 0; };
            byte[] data = ("{\"status\":\"success\",\"data\":{\"resultType\":\"matrix\",\"result\":[{\"metric\":{},\"values\":[[1797724500,\""+value+"\"]]}]}}").getBytes(StandardCharsets.UTF_8);
            try (exchange) { exchange.sendResponseHeaders(200, data.length); exchange.getResponseBody().write(data); }
        });
        http.start();
        var meters = new SimpleMeterRegistry();
        long started = System.nanoTime();
        String outcome = "FAILED", report = "";
        try {
            var metrics = new QueryMetricsTools();
            ReflectionTestUtils.setField(metrics,"metrics",new PrometheusMetrics(JSON,"http://127.0.0.1:"+http.getAddress().getPort(),INSTANCE));
            var beans = new StaticListableBeanFactory();
            beans.addBean("logs",new QueryLogsTools((instance,start,end,errors,limit) -> {
                logsRead.incrementAndGet();
                return new LogQueryProvider.Result("OK",instance,start,end,
                        List.of(new LogQueryProvider.Entry(end.minusSeconds(1),scenario.exception()+": "+scenario.logClue())));
            }));
            var runner = new SupervisorAiOpsRunner(mock(ChatService.class),new DateTimeTools(),
                    new InternalDocsTools(mock(RetrievalService.class)),metrics,beans.getBeanProvider(QueryLogsTools.class),meters);
            var execution = new AiOpsExecutionContext((stage,status,round,stepStart,detail) -> steps.add(new Step(stage,status,
                            stepStart == 0 ? 0 : (System.nanoTime()-stepStart)/1_000_000, detail)),
                    Map.of("instance",INSTANCE,"start",END.minusSeconds(600).toString(),"end",END.toString()));
            execution.investigateAlert("ReplayTimeout","PENDING");
            if (enabled) execution.bindIncidentRecall(incidents.investigationRecall(event,execution::exceptionTypes));
            var aiops = new AiOpsService(runner);
            ChatModel counted = prompt -> {
                calls.incrementAndGet();
                long callStart = System.nanoTime();
                var reply = model.call(prompt);
                var tokens = reply.getMetadata() == null ? null : reply.getMetadata().getUsage();
                usage.add(new Usage(tokens == null ? null : tokens.getPromptTokens(), tokens == null ? null : tokens.getCompletionTokens(),
                        (System.nanoTime()-callStart)/1_000_000));
                return reply;
            };
            var result = aiops.extractFinalReport(aiops.executeAiOpsAnalysis(counted,new ToolCallback[0],
                    "Synthetic connection timeout. Investigate the current alert using the available evidence.",execution).orElseThrow());
            report = result.isValid() ? result.report() : "";
            outcome = result.isValid() && !execution.isTerminated() && execution.acceptReport(report) ? "COMPLETE" : "INCOMPLETE";
        } catch (Exception ex) {
            steps.add(new Step("probe", "failed", 0, ex.getClass().getSimpleName()));
        } finally { http.stop(0); meters.close(); }
        return new Run(scenario.name(),event,history,enabled,modelName,outcome,report,(System.nanoTime()-started)/1_000_000,
                calls.get(),usage,steps,queries,logsRead.get(),scenario.expectedLookup(),scenario.exception());
    }
}
