package org.example.service;

import com.alibaba.cloud.ai.graph.OverAllState;
import org.example.agent.aiops.AiOpsReportError;
import org.example.agent.aiops.AiOpsReportResult;
import org.example.agent.aiops.AiOpsStateKeys;
import org.example.agent.aiops.ScriptedAiOpsRunner;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 阶段 0/1：AiOpsService 通过 AiOpsRunner 测试缝执行，
 * 报告只从独立键读取并做结构校验，整个用例不启动 Spring 容器、不访问真实模型与 MCP 工具。
 */
class AiOpsServiceTest {

    private final ChatModel chatModel = mock(ChatModel.class);
    private final ToolCallback[] toolCallbacks = new ToolCallback[0];

    private static final String VALID_REPORT = """
            # 告警分析报告

            ## 活跃告警清单

            | 告警名称 | 级别 |
            |---------|------|
            | CPU高负载 | P1 |

            ## 告警根因分析 - CPU高负载

            疑似批处理任务导致 CPU 突增。

            ## 结论

            已定位到批处理任务，建议错峰执行。
            """;

    @Test
    void emptyScenario_returnsEmpty_withoutTouchingModel() throws Exception {
        ScriptedAiOpsRunner runner = new ScriptedAiOpsRunner();
        AiOpsService service = new AiOpsService(runner);

        Optional<OverAllState> result = service.executeAiOpsAnalysis(chatModel, toolCallbacks);

        assertThat(result).isEmpty();
        assertThat(runner.requests()).hasSize(1);
        assertThat(runner.requests().get(0).taskPrompt()).isNotBlank();
        verifyNoInteractions(chatModel);
    }

    @Test
    void normalMarkdownReport_isAccepted() throws Exception {
        AiOpsService service = new AiOpsService(
                new ScriptedAiOpsRunner().thenReturn(Optional.of(reportState(VALID_REPORT))));

        OverAllState executed = service.executeAiOpsAnalysis(chatModel, toolCallbacks).orElseThrow();
        AiOpsReportResult result = service.extractFinalReport(executed);

        assertThat(result.isValid()).isTrue();
        assertThat(result.report()).isEqualTo(VALID_REPORT.strip());
        verifyNoInteractions(chatModel);
    }

    @Test
    void jsonPlanText_isRejected() throws Exception {
        String jsonPlan = "{\"decision\":\"EXECUTE\",\"step\":\"查询 CPU 指标\",\"tool\":\"queryPrometheusAlerts\"}";
        AiOpsService service = new AiOpsService(
                new ScriptedAiOpsRunner().thenReturn(Optional.of(reportState(jsonPlan))));

        OverAllState executed = service.executeAiOpsAnalysis(chatModel, toolCallbacks).orElseThrow();
        AiOpsReportResult result = service.extractFinalReport(executed);

        assertThat(result.isValid()).isFalse();
        assertThat(result.errorCode()).isEqualTo(AiOpsReportError.REPORT_INVALID_HEADER);
        assertThat(result.report()).isNull();
    }

    @Test
    void emptyReport_isRejected() throws Exception {
        AiOpsService service = new AiOpsService(
                new ScriptedAiOpsRunner().thenReturn(Optional.of(reportState(""))));

        OverAllState executed = service.executeAiOpsAnalysis(chatModel, toolCallbacks).orElseThrow();
        AiOpsReportResult result = service.extractFinalReport(executed);

        assertThat(result.isValid()).isFalse();
        assertThat(result.errorCode()).isEqualTo(AiOpsReportError.REPORT_EMPTY);
        assertThat(result.report()).isNull();
    }

    @Test
    void reportMissingConclusion_isRejected() throws Exception {
        String withoutConclusion = """
                # 告警分析报告

                ## 活跃告警清单

                | 告警名称 | 级别 |
                |---------|------|
                | CPU高负载 | P1 |

                ## 告警根因分析 - CPU高负载

                疑似批处理任务导致 CPU 突增。
                """;
        AiOpsService service = new AiOpsService(
                new ScriptedAiOpsRunner().thenReturn(Optional.of(reportState(withoutConclusion))));

        OverAllState executed = service.executeAiOpsAnalysis(chatModel, toolCallbacks).orElseThrow();
        AiOpsReportResult result = service.extractFinalReport(executed);

        assertThat(result.isValid()).isFalse();
        assertThat(result.errorCode()).isEqualTo(AiOpsReportError.REPORT_MISSING_SECTION);
        assertThat(result.message()).contains("结论");
        assertThat(result.report()).isNull();
    }

    @Test
    void plannerPlanOnly_isNeverUsedAsReport() throws Exception {
        OverAllState state = new OverAllState(Map.of(AiOpsStateKeys.PLAN, new AssistantMessage(VALID_REPORT)));
        AiOpsService service = new AiOpsService(
                new ScriptedAiOpsRunner().thenReturn(Optional.of(state)));

        OverAllState executed = service.executeAiOpsAnalysis(chatModel, toolCallbacks).orElseThrow();
        AiOpsReportResult result = service.extractFinalReport(executed);

        assertThat(result.isValid()).isFalse();
        assertThat(result.errorCode()).isEqualTo(AiOpsReportError.REPORT_EMPTY);
    }

    private static OverAllState reportState(String report) {
        return new OverAllState(Map.of(AiOpsStateKeys.REPORT, report));
    }
}
