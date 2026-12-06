package org.example.agent.aiops;

import com.alibaba.cloud.ai.graph.agent.interceptor.ModelRequest;
import com.alibaba.cloud.ai.graph.agent.interceptor.ModelResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 阶段 2/3：Planner 模型输出中的计划被写入请求级上下文，并执行总步数闸。
 */
class PlanCaptureInterceptorTest {

    private static final String PLAN_JSON =
            "{\"decision\":\"EXECUTE\",\"expectedTools\":[\"queryPrometheusAlerts\"]}";

    @Test
    void capturesPlanFromPlannerModelResponse() {
        AiOpsExecutionContext context = new AiOpsExecutionContext();
        PlanCaptureInterceptor interceptor = newInterceptor(context);

        interceptor.interceptModel(ModelRequest.builder().build(), request -> ModelResponse.of(
                new AssistantMessage(PLAN_JSON)));

        assertThat(context.plan()).isPresent();
        assertThat(context.plan().orElseThrow().expectedTools()).containsExactly("queryPrometheusAlerts");
        assertThat(context.stepCount()).isEqualTo(1);
    }

    @Test
    void seventhExecuteStep_terminatesDeterministically() {
        assertThat(stepsUntilTermination()).isEqualTo(AiOpsExecutionContext.MAX_STEPS + 1);
        assertThat(stepsUntilTermination()).isEqualTo(AiOpsExecutionContext.MAX_STEPS + 1);
    }

    private static int stepsUntilTermination() {
        AiOpsExecutionContext context = new AiOpsExecutionContext();
        PlanCaptureInterceptor interceptor = newInterceptor(context);
        ModelRequest request = ModelRequest.builder().build();

        for (int i = 0; i < AiOpsExecutionContext.MAX_STEPS; i++) {
            interceptor.interceptModel(request, req -> ModelResponse.of(new AssistantMessage(PLAN_JSON)));
        }
        assertThat(context.stepCount()).isEqualTo(AiOpsExecutionContext.MAX_STEPS);
        assertThat(context.isTerminated()).isFalse();

        assertThatThrownBy(() ->
                interceptor.interceptModel(request, req -> ModelResponse.of(new AssistantMessage(PLAN_JSON))))
                .isInstanceOf(AiOpsTerminatedException.class);
        assertThat(context.isTerminated()).isTrue();
        assertThat(context.terminationReason().orElseThrow()).contains("总步数超过");
        return context.stepCount();
    }

    private static PlanCaptureInterceptor newInterceptor(AiOpsExecutionContext context) {
        return new PlanCaptureInterceptor(context, new AiOpsPlanParser(new ObjectMapper()));
    }
}
