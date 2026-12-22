package org.example.agent.aiops;

import com.alibaba.cloud.ai.graph.OverAllState;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.example.agent.tool.DateTimeTools;
import org.example.agent.tool.InternalDocsTools;
import org.example.agent.tool.QueryLogsTools;
import org.example.agent.tool.QueryMetricsTools;
import org.example.service.ChatService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.ObjectProvider;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 阶段 4：六个编排场景全部用替身模型/替身工具跑通，不依赖外网、不依赖 MCP。
 */
class AiOpsOrchestrationTest {

    private static final String VALID_REPORT = """
            # 告警分析报告

            ## 活跃告警清单
            - CPU高负载

            ## 告警根因分析
            疑似批处理任务导致 CPU 突增。

            ## 结论
            建议错峰执行。
            """;

    @Test
    void scenario1_normalFlow_finishesWithValidatedReport() throws Exception {
        CountingToolCallback tool = new CountingToolCallback("fake_tool");
        ScriptedChatModel model = new ScriptedChatModel()
                .supervisor("planner_agent")
                .planner(planJson("fake_tool", "{}"))
                .supervisor("executor_agent")
                .executorToolCall("fake_tool", "{}")
                .executor("{\"status\":\"SUCCESS\"}")
                .supervisor("planner_agent")
                .planner(VALID_REPORT)
                .supervisor("FINISH");

        var logger = (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(
                org.example.common.RequestEvidence.class);
        var appender = new ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent>();
        appender.start();
        logger.addAppender(appender);
        var run = new java.util.concurrent.FutureTask<>(() -> run(model, 5_000, tool));
        var event = java.util.UUID.randomUUID();
        try {
            org.example.common.RequestEvidence.alertAttempt(event, 1, run);
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
        OverAllState state = run.get();
        assertThat(appender.list).anySatisfy(entry -> {
            String line = entry.getFormattedMessage();
            assertThat(line).contains("trace_id=alert-" + event + "-1")
                    .matches(".*model=[1-9][0-9]* planner=[1-9][0-9]* executor=[1-9][0-9]* .*");
        });

        AiOpsReportResult report = AiOpsReportValidator.validate(
                state.value(AiOpsStateKeys.REPORT, String.class).orElse(null));
        assertThat(report.isValid()).isTrue();
        assertThat(report.report()).contains("## 结论");
        assertThat(tool.executions()).isEqualTo(1);
    }

    @Test
    void scenario2_duplicateCall_isRejectedAndToolExecutesOnce() throws Exception {
        CountingToolCallback tool = new CountingToolCallback("fake_tool");
        ScriptedChatModel model = new ScriptedChatModel()
                .supervisor("planner_agent")
                .planner(planJson("fake_tool", "{}"))
                .supervisor("executor_agent")
                .executorToolCall("fake_tool", "{}")
                .executorToolCall("fake_tool", "{}")
                .executor("{\"status\":\"SUCCESS\"}")
                .supervisor("FINISH");

        run(model, 5_000, tool);

        assertThat(tool.executions()).isEqualTo(1);
        assertThat(promptsContain(model, "DUPLICATE_TOOL_CALL")).isTrue();
    }

    @Test
    void scenario3_endlessSteps_stopAtSixWithPartialReport() throws Exception {
        ScriptedChatModel model = new ScriptedChatModel();
        for (int step = 1; step <= 7; step++) {
            String arguments = "{\"timeRange\":\"t" + step + "\"}";
            model.supervisor("planner_agent").planner(planJson("fake_tool", arguments));
            if (step <= 6) {
                model.supervisor("executor_agent")
                        .executorToolCall("fake_tool", arguments)
                        .executor("{\"status\":\"SUCCESS\"}");
            }
        }
        CountingToolCallback tool = new CountingToolCallback("fake_tool");

        OverAllState state = run(model, 5_000, tool);

        AiOpsReportResult report = AiOpsReportValidator.validate(
                state.value(AiOpsStateKeys.REPORT, String.class).orElse(null));
        assertThat(report.isValid()).isTrue();
        assertThat(report.report()).contains("PARTIAL").contains("总步数超过 6 步");
        assertThat(tool.executions()).isEqualTo(6);
    }

    @Test
    void scenario4_toolTimeout_marksDegradedAndFlowContinues() throws Exception {
        CountingToolCallback slowTool = new CountingToolCallback("fake_tool", 300);
        ScriptedChatModel model = new ScriptedChatModel()
                .supervisor("planner_agent")
                .planner(planJson("fake_tool", "{}"))
                .supervisor("executor_agent")
                .executorToolCall("fake_tool", "{}")
                .executor("{\"status\":\"SUCCESS\"}")
                .supervisor("planner_agent")
                .planner(VALID_REPORT)
                .supervisor("FINISH");

        // 工具超时缩短到 50ms，避免 5s 慢测试
        OverAllState state = run(model, 50, slowTool);

        AiOpsReportResult report = AiOpsReportValidator.validate(
                state.value(AiOpsStateKeys.REPORT, String.class).orElse(null));
        assertThat(report.isValid()).isTrue();
        assertThat(report.report()).contains("degraded=true");
        assertThat(slowTool.executions()).isEqualTo(1);
    }

    @Test
    void scenario5_emptyOrJsonReport_isRejectedWithErrorCode() throws Exception {
        ScriptedChatModel jsonModel = new ScriptedChatModel()
                .supervisor("planner_agent")
                .planner("{\"decision\":\"FINISH\"}")
                .supervisor("FINISH");

        OverAllState jsonState = run(jsonModel, 5_000);
        AiOpsReportResult jsonResult = AiOpsReportValidator.validate(
                jsonState.value(AiOpsStateKeys.REPORT, String.class).orElse(null));
        assertThat(jsonResult.isValid()).isFalse();
        assertThat(jsonResult.errorCode()).isEqualTo(AiOpsReportError.REPORT_EMPTY);

        ScriptedChatModel emptyModel = new ScriptedChatModel()
                .supervisor("planner_agent")
                .planner("")
                .supervisor("FINISH");

        OverAllState emptyState = run(emptyModel, 5_000);
        AiOpsReportResult emptyResult = AiOpsReportValidator.validate(
                emptyState.value(AiOpsStateKeys.REPORT, String.class).orElse(null));
        assertThat(emptyResult.errorCode()).isEqualTo(AiOpsReportError.REPORT_EMPTY);
    }

    @Test
    void scenario6_planMismatch_doesNotExecuteTool() throws Exception {
        CountingToolCallback plannedTool = new CountingToolCallback("fake_tool");
        CountingToolCallback otherTool = new CountingToolCallback("other_tool");
        ScriptedChatModel model = new ScriptedChatModel()
                .supervisor("planner_agent")
                .planner(planJson("fake_tool", "{}"))
                .supervisor("executor_agent")
                .executorToolCall("other_tool", "{}")
                .executor("{\"status\":\"SUCCESS\"}")
                .supervisor("FINISH");

        run(model, 5_000, plannedTool, otherTool);

        assertThat(plannedTool.executions()).isZero();
        assertThat(otherTool.executions()).isZero();
        assertThat(promptsContain(model, "PLAN_MISMATCH")).isTrue();
    }

    private OverAllState run(ScriptedChatModel model, long toolTimeoutMillis, ToolCallback... tools) throws Exception {
        SupervisorAiOpsRunner runner = newRunner(toolTimeoutMillis);
        Optional<OverAllState> result = runner.run(new AiOpsRequest(model, tools, "分析当前告警"));
        assertThat(result).isPresent();
        return result.get();
    }

    private static SupervisorAiOpsRunner newRunner(long toolTimeoutMillis) {
        ObjectProvider<QueryLogsTools> queryLogsProvider = new ObjectProvider<>() {
            @Override
            public QueryLogsTools getObject() {
                return null;
            }

            @Override
            public QueryLogsTools getObject(Object... args) {
                return null;
            }

            @Override
            public QueryLogsTools getIfAvailable() {
                return null;
            }

            @Override
            public QueryLogsTools getIfUnique() {
                return null;
            }
        };
        return new SupervisorAiOpsRunner(
                new ChatService(),
                new DateTimeTools(),
                new InternalDocsTools(null),
                new QueryMetricsTools(),
                queryLogsProvider,
                new SimpleMeterRegistry(),
                toolTimeoutMillis);
    }

    private static String planJson(String tool, String arguments) {
        return "{\"decision\":\"EXECUTE\",\"step\":\"调用测试工具\",\"expectedTools\":[\""
                + tool + "\"],\"arguments\":" + arguments + "}";
    }

    private static boolean promptsContain(ScriptedChatModel model, String needle) {
        return model.prompts().stream()
                .anyMatch(prompt -> String.valueOf(prompt.getInstructions()).contains(needle));
    }
}
