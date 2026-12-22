package org.example.agent.aiops;

import com.alibaba.cloud.ai.graph.agent.interceptor.ToolCallHandler;
import com.alibaba.cloud.ai.graph.agent.interceptor.ToolCallRequest;
import com.alibaba.cloud.ai.graph.agent.interceptor.ToolCallResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 阶段 2/3：Executor 执行前的计划校验、重复调用闸、单次工具超时闸、整请求超时闸。
 */
class PlanEnforcementInterceptorTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AiOpsExecutionContext context = new AiOpsExecutionContext();
    private final AtomicInteger realToolExecutions = new AtomicInteger();

    private final ToolCallHandler realHandler = request -> {
        realToolExecutions.incrementAndGet();
        return ToolCallResponse.of(request.getToolCallId(), request.getToolName(), "ok");
    };

    private ExecutorService toolExecutor;
    private PlanEnforcementInterceptor interceptor;

    @BeforeEach
    void setUp() {
        toolExecutor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "aiops-tool-test");
            thread.setDaemon(true);
            return thread;
        });
        context.updatePlan(new AiOpsPlan(
                "EXECUTE",
                "查询 Prometheus 告警",
                List.of("queryPrometheusAlerts"),
                Map.of("region", "ap-guangzhou", "timeRange", "近1小时")));
        interceptor = new PlanEnforcementInterceptor(
                context,
                new AiOpsPlanValidator(Set.of("queryPrometheusAlerts", "queryLogs"), objectMapper),
                objectMapper,
                toolExecutor);
    }

    @AfterEach
    void tearDown() {
        toolExecutor.shutdownNow();
    }

    @Test
    void wrongToolName_isRejectedWithoutExecutingTool() {
        ToolCallResponse response = interceptor.interceptToolCall(
                request("queryLogs", "{\"region\":\"ap-guangzhou\",\"timeRange\":\"近1小时\"}"), realHandler);

        assertThat(realToolExecutions).hasValue(0);
        assertThat(response.getResult()).contains("\"code\":\"PLAN_MISMATCH\"");
        assertThat(context.planMismatchCount()).isEqualTo(1);
    }

    @Test
    void wrongRegion_isRejectedWithoutExecutingTool() {
        ToolCallResponse response = interceptor.interceptToolCall(
                request("queryPrometheusAlerts", "{\"region\":\"ap-shanghai\",\"timeRange\":\"近1小时\"}"), realHandler);

        assertThat(realToolExecutions).hasValue(0);
        assertThat(response.getResult()).contains("PLAN_MISMATCH").contains("region");
    }

    @Test
    void secondMismatch_terminatesImmediately() {
        ToolCallRequest wrongCall = request("queryLogs", "{}");

        interceptor.interceptToolCall(wrongCall, realHandler);
        assertThatThrownBy(() -> interceptor.interceptToolCall(wrongCall, realHandler))
                .isInstanceOf(AiOpsTerminatedException.class);

        assertThat(realToolExecutions).hasValue(0);
        assertThat(context.planMismatchCount()).isEqualTo(2);
        assertThat(context.isTerminated()).isTrue();
        assertThat(context.terminationReason()).isPresent();
    }

    @Test
    void matchingPlan_executesTool() {
        interceptor.interceptToolCall(validRequest(), realHandler);

        assertThat(realToolExecutions).hasValue(1);
        assertThat(context.planMismatchCount()).isZero();
    }

    @Test
    void duplicateCallWithNormalizedArguments_isRejected() {
        ToolCallResponse first = interceptor.interceptToolCall(validRequest(), realHandler);
        ToolCallResponse second = interceptor.interceptToolCall(
                request("queryPrometheusAlerts",
                        "{\"timeRange\":\"近1小时\",\"region\":\"AP-Guangzhou\",\"empty\":\"  \"}"),
                realHandler);

        assertThat(first.getResult()).isEqualTo("ok");
        assertThat(realToolExecutions).hasValue(1);
        assertThat(second.getResult()).contains("\"code\":\"DUPLICATE_TOOL_CALL\"");
        assertThat(context.toolExecutions())
                .anyMatch(execution -> AiOpsToolExecution.STATUS_DUPLICATE.equals(execution.status()));
    }

    @Test
    void toolTimeout_marksDegradedAndReturnsToPlanner() {
        PlanEnforcementInterceptor shortTimeoutInterceptor = new PlanEnforcementInterceptor(
                context,
                new AiOpsPlanValidator(Set.of("queryPrometheusAlerts"), objectMapper),
                objectMapper,
                toolExecutor,
                50);
        ToolCallHandler slowHandler = request -> {
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return ToolCallResponse.of(request.getToolCallId(), request.getToolName(), "late");
        };

        ToolCallResponse response = shortTimeoutInterceptor.interceptToolCall(validRequest(), slowHandler);

        assertThat(response.getResult()).contains("\"code\":\"TOOL_TIMEOUT\"").contains("degraded");
        assertThat(context.isDegraded()).isTrue();
        assertThat(context.isTerminated()).isFalse();
    }

    @Test
    void requestTimeout_terminatesBeforeCallingTool() {
        AiOpsExecutionContext timedOutContext = new AiOpsExecutionContext(
                System.nanoTime() - TimeUnit.SECONDS.toNanos(61));
        PlanEnforcementInterceptor gate = new PlanEnforcementInterceptor(
                timedOutContext,
                new AiOpsPlanValidator(Set.of("queryPrometheusAlerts"), objectMapper),
                objectMapper,
                toolExecutor);

        assertThatThrownBy(() -> gate.interceptToolCall(validRequest(), realHandler))
                .isInstanceOf(AiOpsTerminatedException.class);

        assertThat(realToolExecutions).hasValue(0);
        assertThat(timedOutContext.isTerminated()).isTrue();
        assertThat(timedOutContext.terminationReason().orElseThrow()).contains("整请求超时");
    }

    @Test
    void terminatedContext_doesNotExecuteNewTools() {
        context.markTerminated("总步数超过 6 步");

        ToolCallResponse response = interceptor.interceptToolCall(validRequest(), realHandler);

        assertThat(realToolExecutions).hasValue(0);
        assertThat(response.getResult()).contains("\"code\":\"TERMINATED\"");
    }

    @Test
    void scopedPlanCannotOverrideAlertInstance() {
        var scoped = new AiOpsExecutionContext((s,o,r,t,d) -> {}, Map.of("instance","seckill-01"));
        scoped.updatePlan(new AiOpsPlan("EXECUTE","logs",List.of("queryLogs"),Map.of("instance","other")));
        var guard = new PlanEnforcementInterceptor(scoped,
                new AiOpsPlanValidator(Set.of("queryLogs"),objectMapper),objectMapper,toolExecutor);
        var result = guard.interceptToolCall(request("queryLogs","{\"instance\":\"other\"}"),realHandler);
        assertThat(result.getResult()).contains("PLAN_MISMATCH");
        assertThat(realToolExecutions).hasValue(0);
    }

    @Test
    void executeIsDispatchedOnceAndOnlyValidatedReportEndsRouting() {
        var context = new AiOpsExecutionContext((s,o,r,t,d) -> {}, Map.of("instance","seckill-01"));
        assertThat(context.nextRoute()).isEqualTo("planner_agent");
        context.updatePlan(new AiOpsPlan("EXECUTE","lookup",List.of("queryLogs"),Map.of()));
        context.recordStep();
        assertThat(context.nextRoute()).isEqualTo("executor_agent");
        assertThat(context.nextRoute()).isEqualTo("planner_agent");
        context.updatePlan(new AiOpsPlan("FINISH","",List.of(),Map.of()));
        assertThat(context.nextRoute()).isEqualTo("planner_agent");
        context.reportReady(true);
        assertThat(context.nextRoute()).isEqualTo("FINISH");
    }

    @Test
    void scopedReportRequiresObservedTools() {
        var scoped = new AiOpsExecutionContext((s,o,r,t,d) -> {}, Map.of("instance","seckill-01"));
        scoped.requireLogs(true);
        assertThat(scoped.acceptReport("report")).isFalse();
        scoped.observe("queryMetricRange","OK","samples=61");
        scoped.observe("queryLogs","DUPLICATE","rejected");
        assertThat(scoped.acceptReport("report")).isFalse();
        scoped.observe("queryLogs","EMPTY","rows=0");
        assertThat(scoped.acceptReport("queryLogs EMPTY")).isTrue();
        assertThat(scoped.limitedReport().orElseThrow()).contains("无法确认业务根因", "samples=61", "rows=0")
                .doesNotContain("rejected");
        assertThat(scoped.acceptReport("queryErrorLogs EMPTY")).isFalse();
    }

    private static ToolCallRequest validRequest() {
        return request("queryPrometheusAlerts", "{\"region\":\"ap-guangzhou\",\"timeRange\":\"近1小时\"}");
    }

    private static ToolCallRequest request(String toolName, String arguments) {
        return ToolCallRequest.builder()
                .toolName(toolName)
                .arguments(arguments)
                .toolCallId("call-1")
                .context(Map.of())
                .build();
    }
    @org.junit.jupiter.api.Test
    void drillMustNotClaimProductionImpact() {
        var ctx = new AiOpsExecutionContext((s,o,r,t,d) -> {}, Map.of("instance","seckill-01"));
        ctx.setDrill(true);
        ctx.observe("queryMetricRange", "OK", "PENDING");
        ctx.observe("queryLogsByTraceId", "OK", "rows=1");
        org.junit.jupiter.api.Assertions.assertFalse(ctx.acceptReport("## 结论 演练发生在生产，深层根因待验证"));
        org.junit.jupiter.api.Assertions.assertFalse(ctx.acceptReport("演练 深层根因待验证 ## 结论 Redis 性能退化"));
        org.junit.jupiter.api.Assertions.assertTrue(ctx.acceptReport("## 结论 演练观测到读取超时，深层根因待验证"));
    }
    @org.junit.jupiter.api.Test
    void plannerReceivesExceptionTypeWithoutRawLog() {
        var ctx = new AiOpsExecutionContext((s,o,r,t,d) -> {}, Map.of("instance","seckill-01"));
        ctx.observe("queryMetricRange", "OK", "samples=2");
        ctx.captureExceptionTypes("ERROR java.lang.NumberFormatException: private-value");
        org.junit.jupiter.api.Assertions.assertFalse(ctx.observations().contains("private-value"));
        org.junit.jupiter.api.Assertions.assertTrue(ctx.observations().contains("NumberFormatException"));
        org.junit.jupiter.api.Assertions.assertFalse(ctx.acceptReport("无异常详情"));
        org.junit.jupiter.api.Assertions.assertTrue(ctx.acceptReport("日志出现 NumberFormatException"));
    }

    @Test void compactEvenWhenWorkspaceOffline() {
        context.bindLogs(java.util.UUID.randomUUID(),"/nonexistent/log.sock");
        var result=interceptor.compactLogs("""
                {"status":"OK","entries":[{"message":"private SQLTransientConnectionException: Connection is not available timed out"}]}
                """);
        assertThat(result).doesNotContain("private","Connection").contains("UNAVAILABLE","\"timeout\":true");
        assertThat(context.exceptionTypes()).contains("SQLTransientConnectionException");
        assertThat(context.workspace().available()).isFalse();
        assertThat(interceptor.compactLogs("{\"status\":\"EMPTY\",\"entries\":[]}")).contains("SKIPPED");
        assertThat(interceptor.compactLogs("sensitive")).doesNotContain("sensitive");
        assertThat(context.budget()).isEqualTo(6);
    }

    @Test void retrievesSimilarRunbookWithoutLeakingMetadataOrCountingItAsEvidence() {
        context.investigateAlert("NewRedisAlarm","REDIS_SECONDS");
        var result=interceptor.compactGuide("""
                [{"ref":"disk.md#0","content":"Runbook Disk DISK_FREE_RATIO"},
                 {"ref":"redis.md#0","content":"Runbook Redis REDIS_SECONDS lookup","metadata":"private"}]
                """);
        assertThat(result).contains("redis.md#0").doesNotContain("private","lookup");
        assertThat(context.followUpInstruction()).contains("REDIS_SECONDS lookup").doesNotContain("private");
        assertThat(context.observations()).doesNotContain("lookup");
        assertThat(interceptor.compactGuide("{\"status\":\"error\",\"message\":\"secret\"}"))
                .contains("UNAVAILABLE").doesNotContain("secret");
        assertThat(interceptor.compactGuide("[]")).contains("EMPTY");
    }
}
