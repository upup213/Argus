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
}
