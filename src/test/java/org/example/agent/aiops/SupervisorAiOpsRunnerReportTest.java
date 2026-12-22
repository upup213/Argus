package org.example.agent.aiops;

import com.alibaba.cloud.ai.graph.OverAllState;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 阶段 1/3：报告键分离、PARTIAL 四要素与降级标记。
 */
class SupervisorAiOpsRunnerReportTest {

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
    void finishMarkdown_isPromotedToReportKey() {
        OverAllState state = stateWithPlan(VALID_REPORT);

        SupervisorAiOpsRunner.promoteFinishReport(state, new AiOpsExecutionContext());

        assertThat(state.value(AiOpsStateKeys.REPORT, String.class)).contains(VALID_REPORT);
    }

    @Test
    void jsonPlan_isNotPromotedToReportKey() {
        OverAllState state = stateWithPlan("{\"decision\":\"EXECUTE\",\"step\":\"查询 CPU 指标\"}");

        SupervisorAiOpsRunner.promoteFinishReport(state, new AiOpsExecutionContext());

        assertThat(state.value(AiOpsStateKeys.REPORT, String.class)).isEmpty();
    }

    @Test
    void degradedExecution_marksFinalReport() {
        OverAllState state = stateWithPlan(VALID_REPORT);
        AiOpsExecutionContext context = new AiOpsExecutionContext();
        context.markDegraded();

        SupervisorAiOpsRunner.promoteFinishReport(state, context);

        assertThat(state.value(AiOpsStateKeys.REPORT, String.class).orElseThrow())
                .contains("degraded=true");
    }

    @Test
    void terminatedState_containsFourElementsOfPartialReport() {
        AiOpsExecutionContext context = new AiOpsExecutionContext();
        context.recordStep();
        context.recordStep();
        context.recordToolExecution(new AiOpsToolExecution(
                "queryPrometheusAlerts", "{\"region\":\"ap-guangzhou\"}", "告警 2 条", AiOpsToolExecution.STATUS_SUCCESS));

        OverAllState state = SupervisorAiOpsRunner.buildTerminatedState("总步数超过 6 步", context);

        AiOpsReportResult result = AiOpsReportValidator.validate(
                state.value(AiOpsStateKeys.REPORT, String.class).orElse(null));
        assertThat(result.isValid()).isTrue();
        assertThat(result.report())
                .contains("PARTIAL")
                .contains("停在第几步：2 / 6")
                .contains("终止原因：总步数超过 6 步")
                .contains("最后一次调用及返回：queryPrometheusAlerts")
                .contains("已有证据")
                .contains("告警 2 条")
                .contains("缺失与建议");
    }

    private static OverAllState stateWithPlan(String text) {
        return new OverAllState(Map.of(AiOpsStateKeys.PLAN, new AssistantMessage(text)));
    }
    @org.junit.jupiter.api.Test
    void scopedLogPlanCallsToolOnceThenReturnsToModel() {
        var scope = java.util.Map.of("instance","seckill-01","start","a","end","b");
        var ctx = new AiOpsExecutionContext((s,o,r,t,d)->{},scope);
        ctx.updatePlan(new AiOpsPlan("EXECUTE","logs",java.util.List.of("queryLogs"),scope));
        ctx.recordStep();
        var model=SupervisorAiOpsRunner.guardedExecutor(prompt -> null,ctx);
        var prompt=new org.springframework.ai.chat.prompt.Prompt("test");
        org.junit.jupiter.api.Assertions.assertEquals("queryLogs",model.call(prompt).getResult().getOutput().getToolCalls().get(0).name());
        org.junit.jupiter.api.Assertions.assertNull(model.call(prompt));
        ctx.recordStep();
        ctx.updatePlan(new AiOpsPlan("EXECUTE","logs",java.util.List.of("queryLogs"),java.util.Map.of()));
        org.junit.jupiter.api.Assertions.assertNull(model.call(prompt));
    }
}
