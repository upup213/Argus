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

    @Test void timeoutDoesNotShortCircuitFollowUpsAndModelCannotChangeTarget() {
        var traces = new java.util.ArrayList<String>();
        var ctx = new AiOpsExecutionContext((stage,outcome,r,t,d)->traces.add(stage+"/"+outcome),
                java.util.Map.of("instance","test","start","t1","end","t2","businessTraceId","trace"));
        ctx.investigateAlert("Example","PENDING");
        ctx.enableFollowUp(true);
        ctx.requireLogs(true);
        for (String metric:java.util.List.of("PENDING","ACTIVE","MAX_POOL")) {
            ctx.recordStep();
            ctx.sampled(metric,0);
            ctx.observe("queryMetricRange","OK",metric);
        }
        ctx.recordStep();
        ctx.observe("queryLogsByTraceId","OK","rows=12 HIKARI_TIMEOUT");
        assertThat(ctx.limitedReport()).isEmpty();
        var interceptor=newInterceptor(ctx);
        interceptor.interceptModel(ModelRequest.builder().build(), req-> ModelResponse.of(
                new AssistantMessage("locks")));
        var plan=ctx.plan().orElseThrow();
        assertThat(plan.expectedTools()).containsExactly("queryDatabaseLockWaits");
        assertThat(plan.arguments()).containsExactlyEntriesOf(java.util.Map.of("instance","test"));
        var mapper=new ObjectMapper();
        assertThat(ctx.allowedDatabaseCall("queryDatabaseLockWaits",mapper.createObjectNode().put("instance","other"))).isFalse();
        assertThat(ctx.allowedDatabaseCall("querySlowQueries",mapper.createObjectNode().put("instance","test"))).isFalse();
        ctx.observe("queryDatabaseLockWaits","EMPTY","EMPTY");
        interceptor.interceptModel(ModelRequest.builder().build(), req-> ModelResponse.of(
                new AssistantMessage("{\"decision\":\"EXECUTE\",\"step\":\"HTTP_P99_SECONDS\",\"instance\":\"other\"}")));
        assertThat(ctx.plan().orElseThrow().arguments()).containsEntry("instance","test").containsEntry("businessTraceId","trace");
        assertThat(traces).contains("decision/model","decision/rejected","decision/invalid-fallback");
        assertThat(ctx.evidenceReport()).contains("SQLTransientConnectionException");
    }

    @Test void webPlannerCannotAskUsersToDiagnoseOrSelectTools() {
        var ctx=new AiOpsExecutionContext((s,o,r,t,d)->{},
                java.util.Map.of("instance","test","start","s","end","e"));
        ctx.investigateWeb("查连接超时原因");
        ctx.enableFollowUp(false);
        var response=newInterceptor(ctx).interceptModel(ModelRequest.builder().build(),req ->
                ModelResponse.of(new AssistantMessage("根因是数据库吗？请你选择工具")));
        assertThat(((AssistantMessage)response.getMessage()).getText()).doesNotContain("根因","选择工具");
        assertThat(ctx.plan().orElseThrow().expectedTools()).containsExactly("queryMetricRange");
        assertThat(ctx.verifiedObservations()).isEmpty();
        ctx.webSample("PENDING",0,3);
        assertThat(ctx.webFindings()).contains("排队").doesNotContain("？");
    }
}
