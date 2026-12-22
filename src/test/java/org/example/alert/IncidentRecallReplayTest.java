package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.config.AlertingDatabaseConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.*;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import com.sun.net.httpserver.HttpServer;
import org.example.agent.aiops.*;
import org.example.agent.tool.*;
import org.example.service.*;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.*;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.test.util.ReflectionTestUtils;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import static org.mockito.Mockito.mock;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="ARGUS_REPLAY_JDBC", matches="jdbc:postgresql://localhost:[0-9]+/argus_replay_memory")
public class IncidentRecallReplayTest {
    private JdbcTemplate db;
    private IncidentService incidents;
    private final ObjectMapper json = new ObjectMapper();

    public static void main(String[] args) throws Exception {
        new IncidentRecallReplayTest().historyIsScopedAndCurrent();
        System.out.println("INCIDENT_RECALL_PASS");
    }

    private UUID event(String name, Map<String,String> overrides, int minutes) throws Exception {
        var labels = new HashMap<>(Map.of("service","checkout","environment","lab","symptom","pool-wait","version","v2"));
        labels.putAll(overrides);
        var id = UUID.randomUUID();
        db.update("""
                insert into alert_events(id,event_key,fingerprint,alert_name,status,starts_at,labels,first_received_at,last_received_at)
                values(?,?,?,?,'firing',now()-?*interval '1 minute',?::jsonb,now(),now())
                """, id,id.toString(),id.toString(),name,minutes,json.writeValueAsString(labels));
        return id;
    }

    private void change(UUID id, int version, String action, String cause) {
        incidents.change(id,new IncidentService.Change(version,action,"tester","replay",null,
                "TimeoutError",cause,"pool busy","historical fix","checked"));
    }

    @Test void historyIsScopedAndCurrent() throws Exception {
        String jdbc = System.getenv("ARGUS_REPLAY_JDBC");
        if (jdbc == null || !jdbc.matches("jdbc:postgresql://localhost:[0-9]+/argus_replay_memory"))
            throw new IllegalArgumentException("Disposable local PostgreSQL required");
        var source = new DriverManagerDataSource(jdbc,"argustest","");
        new AlertingDatabaseConfiguration().alertingSchemaInitializer(source).afterPropertiesSet();
        db = new JdbcTemplate(source);
        var tx = new DataSourceTransactionManager(source);
        incidents = new IncidentService(db,new AlertEventRepository(db,json,tx),json);
        var prior = event("OldAlarm",Map.of(),20);
        var current = event("NewAlarm",Map.of(),10);
        var codes = Set.of("TimeoutError");
        var tool = new IncidentRecallTool(incidents,current,codes);
        assertEquals("",tool.recallConfirmedIncidents());
        new TransactionTemplate(tx).executeWithoutResult(status -> change(prior,0,"CONFIRM","initial-cause"));
        assertTrue(incidents.recall(current,codes).isEmpty());
        var text = tool.recallConfirmedIncidents();
        assertTrue(text.contains(prior+" v1") && text.contains("initial-cause") && text.contains("pool busy"));
        assertTrue(new IncidentRecallTool(incidents,current,Set.of("Other")).recallConfirmedIncidents().isEmpty());
        for (var overrides : List.of(Map.of("environment","other"),Map.of("service","other"),Map.of("symptom","other"),
                Map.of("version","v1"),Map.of("version",""),Map.of("drill","true"),Map.of("argus_env","other"))) {
            assertEquals("",new IncidentRecallTool(incidents,event("NewAlarm",overrides,5),codes).recallConfirmedIncidents());
        }
        assertEquals("",new IncidentRecallTool(incidents,event("NewAlarm",Map.of(),30),codes).recallConfirmedIncidents());
        var same = event("OldAlarm",Map.of(),5);
        assertEquals(1,incidents.recall(same,Set.of()).size());
        var conflict = new IncidentRecallTool(incidents,same,Set.of("Other")).recallConfirmedIncidents();
        assertTrue(conflict.contains("冲突") && !conflict.contains("historical fix"));
        new TransactionTemplate(tx).executeWithoutResult(status -> change(prior,1,"CORRECT","fixed-cause"));
        text = tool.recallConfirmedIncidents();
        assertTrue(text.contains(prior+" v2") && text.contains("fixed-cause") && !text.contains("initial-cause"));
        verifySupervisor(current, prior, "TimeoutError", true);
        verifySupervisor(same, prior, "CurrentFailureException", false);
        System.out.println("INCIDENT_RECALL_SUPERVISOR_PASS");
        new TransactionTemplate(tx).executeWithoutResult(status -> change(prior,2,"REVOKE","unused"));
        assertEquals("",tool.recallConfirmedIncidents());
        assertEquals(3,db.queryForObject("select count(*) from incident_history where root_id=?",Integer.class,prior));
    }

    private void verifySupervisor(UUID event, UUID prior, String exception, boolean matches) throws Exception {
        var http = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        http.createContext("/api/v1/query_range", exchange -> {
            byte[] data = "{\"status\":\"success\",\"data\":{\"resultType\":\"matrix\",\"result\":[{\"metric\":{},\"values\":[[1797580740,\"2\"]]}]}}".getBytes(StandardCharsets.UTF_8);
            try (exchange) { exchange.sendResponseHeaders(200, data.length); exchange.getResponseBody().write(data); }
        });
        http.start();
        var meters = new SimpleMeterRegistry();
        try {
            var metrics = new QueryMetricsTools();
            ReflectionTestUtils.setField(metrics, "metrics", new PrometheusMetrics(json,
                    "http://127.0.0.1:" + http.getAddress().getPort(), "replay-bound"));
            var beans = new StaticListableBeanFactory();
            beans.addBean("logs", new QueryLogsTools((instance, start, end, errors, limit) ->
                    new LogQueryProvider.Result("OK", instance, start, end,
                            List.of(new LogQueryProvider.Entry(end.minusSeconds(1), exception+": observed failure")))));
            var runner = new SupervisorAiOpsRunner(mock(ChatService.class), new DateTimeTools(),
                    new InternalDocsTools(mock(RetrievalService.class)), metrics, beans.getBeanProvider(QueryLogsTools.class), meters);
            var traces = new ArrayList<String>();
            var end = Instant.parse("2026-12-20T00:00:00Z");
            var execution = new AiOpsExecutionContext((stage, outcome, round, start, detail) ->
                    traces.add(stage+" "+outcome+" "+detail),
                    Map.of("instance","replay-bound", "start",end.minusSeconds(600).toString(),"end",end.toString()));
            execution.investigateAlert("Replay", "PENDING");
            execution.bindIncidentRecall(incidents.investigationRecall(event, execution::exceptionTypes));
            var decisions = new ArrayDeque<>(matches ? List.of("PENDING","logs","history","finish")
                    : List.of("PENDING","logs","history","ACTIVE","finish"));
            ChatModel model = prompt -> {
                String instructions = prompt.getInstructions().toString();
                String choice = decisions.removeFirst();
                assertFalse(instructions.contains("fixed-cause") || instructions.contains("historical fix"));
                if (choice.equals("history")) assertTrue(instructions.contains(exception));
                if (choice.equals("finish")) assertTrue(instructions.contains(prior+" v2"));
                return new ChatResponse(List.of(new Generation(new AssistantMessage(choice))));
            };
            var aiops = new AiOpsService(runner);
            var report = aiops.extractFinalReport(aiops.executeAiOpsAnalysis(model, new ToolCallback[0], "fixture", execution).orElseThrow());
            assertTrue(report.isValid(), traces.toString());
            assertTrue(decisions.isEmpty(), traces.toString());
            assertTrue(report.report().contains(exception) && report.report().contains("深层根因待验证"));
            assertTrue(report.report().contains(matches ? "异常相同，根因待验证" : "与现场异常冲突，以现场证据为准"));
            assertFalse(report.report().contains("fixed-cause") || report.report().contains("historical fix"));
            assertTrue(traces.stream().anyMatch(t -> t.equals("executor OK recallIncidentReferences cases=1")), traces.toString());
            assertEquals(!matches, report.report().contains("metric=ACTIVE"));
        } finally { http.stop(0); meters.close(); }
    }
}
