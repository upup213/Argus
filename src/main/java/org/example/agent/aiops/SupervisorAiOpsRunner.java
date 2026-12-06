package org.example.agent.aiops;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.flow.agent.SupervisorAgent;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.agent.tool.DateTimeTools;
import org.example.agent.tool.InternalDocsTools;
import org.example.agent.tool.QueryLogsTools;
import org.example.agent.tool.QueryMetricsTools;
import org.example.service.ChatService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

/**
 * 生产用 AI Ops 编排实现：保留原有 SupervisorAgent（Planner + Executor）流程，
 * 模型与工具由构造注入的 Bean 和请求对象提供，不再由调用方自行组装 Agent。
 */
@Component
public class SupervisorAiOpsRunner implements AiOpsRunner {

    private static final Logger logger = LoggerFactory.getLogger(SupervisorAiOpsRunner.class);

    private final ChatService chatService;
    private final DateTimeTools dateTimeTools;
    private final InternalDocsTools internalDocsTools;
    private final QueryMetricsTools queryMetricsTools;
    private final QueryLogsTools queryLogsTools;
    private final MeterRegistry meterRegistry;
    private final long toolTimeoutMillis;

    @Autowired
    public SupervisorAiOpsRunner(ChatService chatService,
                                 DateTimeTools dateTimeTools,
                                 InternalDocsTools internalDocsTools,
                                 QueryMetricsTools queryMetricsTools,
                                 ObjectProvider<QueryLogsTools> queryLogsToolsProvider,
                                 MeterRegistry meterRegistry) {
        this(chatService, dateTimeTools, internalDocsTools, queryMetricsTools,
                queryLogsToolsProvider, meterRegistry, PlanEnforcementInterceptor.DEFAULT_TOOL_TIMEOUT_MILLIS);
    }

    /**
     * 允许测试缩短单次工具超时，避免 5s 慢测试。
     */
    SupervisorAiOpsRunner(ChatService chatService,
                          DateTimeTools dateTimeTools,
                          InternalDocsTools internalDocsTools,
                          QueryMetricsTools queryMetricsTools,
                          ObjectProvider<QueryLogsTools> queryLogsToolsProvider,
                          MeterRegistry meterRegistry,
                          long toolTimeoutMillis) {
        this.chatService = chatService;
        this.dateTimeTools = dateTimeTools;
        this.internalDocsTools = internalDocsTools;
        this.queryMetricsTools = queryMetricsTools;
        // Mock 模式下才有该 Bean；真实环境由 MCP 提供日志查询工具
        this.queryLogsTools = queryLogsToolsProvider.getIfAvailable();
        this.meterRegistry = meterRegistry;
        this.toolTimeoutMillis = toolTimeoutMillis;
    }

    @Override
    public Optional<OverAllState> run(AiOpsRequest request) throws GraphRunnerException {
        logger.info("开始执行 AI Ops 多 Agent 协作流程");

        ChatModel chatModel = request.chatModel();
        ToolCallback[] toolCallbacks = request.toolCallbacks();
        Object[] methodTools = chatService.buildMethodToolsArray(
                dateTimeTools, internalDocsTools, queryMetricsTools, queryLogsTools);

        // 每次请求独立的执行上下文与拦截器，禁止静态可变状态
        ObjectMapper objectMapper = new ObjectMapper();
        AiOpsExecutionContext executionContext = new AiOpsExecutionContext();
        ExecutorService requestExecutor = Executors.newCachedThreadPool(daemonThreadFactory());
        PlanCaptureInterceptor planCapture = new PlanCaptureInterceptor(
                executionContext, new AiOpsPlanParser(objectMapper));
        PlanEnforcementInterceptor planEnforcement = new PlanEnforcementInterceptor(
                executionContext,
                new AiOpsPlanValidator(collectAllowedTools(toolCallbacks, methodTools), objectMapper),
                objectMapper,
                requestExecutor,
                toolTimeoutMillis);

        // 构建 Planner 和 Executor Agent
        ReactAgent plannerAgent = buildPlannerAgent(chatModel, toolCallbacks, methodTools, planCapture);
        ReactAgent executorAgent = buildExecutorAgent(chatModel, toolCallbacks, methodTools, planEnforcement);

        // 构建 Supervisor Agent
        SupervisorAgent supervisorAgent = SupervisorAgent.builder()
                .name("ai_ops_supervisor")
                .description("负责调度 Planner 与 Executor 的多 Agent 控制器")
                .model(chatModel)
                .systemPrompt(buildSupervisorSystemPrompt())
                .subAgents(List.of(plannerAgent, executorAgent))
                .build();

        logger.info("调用 Supervisor Agent 开始编排...");
        Timer.Sample sample = Timer.start(meterRegistry);
        Counter c = meterRegistry.counter("argus.llm.calls", "endpoint", "ai_ops");
        try {
            Future<Optional<OverAllState>> future = requestExecutor.submit(
                    () -> supervisorAgent.invoke(request.taskPrompt()));
            Optional<OverAllState> result;
            try {
                result = future.get(AiOpsExecutionContext.REQUEST_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS);
            } catch (TimeoutException e) {
                future.cancel(true);
                String reason = "整请求超时(" + AiOpsExecutionContext.REQUEST_TIMEOUT_MILLIS + "ms)";
                executionContext.markTerminated(reason);
                logger.warn("{}，终止编排", reason);
                return Optional.of(buildTerminatedState(reason, executionContext));
            }
            result.ifPresent(state -> promoteFinishReport(state, executionContext));
            return result;
        } catch (Exception e) {
            AiOpsTerminatedException terminated = findTermination(e);
            if (terminated != null) {
                logger.warn("计划校验/闸门触发终止: {}", terminated.getMessage());
                return Optional.of(buildTerminatedState(terminated.getMessage(), executionContext));
            }
            Throwable cause = e instanceof ExecutionException ? e.getCause() : e;
            if (cause instanceof GraphRunnerException graphRunnerException) {
                throw graphRunnerException;
            }
            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new GraphRunnerException("AI Ops 执行失败", cause);
        } finally {
            requestExecutor.shutdownNow();
            sample.stop(Timer.builder("argus.llm.latency")
                    .tag("endpoint", "ai_ops")
                    .register(meterRegistry));
            c.increment();
        }
    }

    private static ThreadFactory daemonThreadFactory() {
        return runnable -> {
            Thread thread = new Thread(runnable, "aiops-request");
            thread.setDaemon(true);
            return thread;
        };
    }

    /**
     * 汇总 Planner 可调用的工具名，作为 Executor 执行前的白名单。
     */
    private static Set<String> collectAllowedTools(ToolCallback[] toolCallbacks, Object[] methodTools) {
        Set<String> names = new LinkedHashSet<>();
        for (ToolCallback callback : toolCallbacks) {
            names.add(callback.getToolDefinition().name());
        }
        for (ToolCallback callback : ToolCallbacks.from(methodTools)) {
            names.add(callback.getToolDefinition().name());
        }
        return names;
    }

    /**
     * 闸门终止时产出 PARTIAL 报告，包含四要素：
     * 停在第几步 / 最后一次调用及返回 / 已有证据 / 缺什么并建议人工查什么。
     */
    static OverAllState buildTerminatedState(String reason, AiOpsExecutionContext context) {
        String lastCall = context.lastToolExecution()
                .map(SupervisorAiOpsRunner::describeExecution)
                .orElse("无（终止前未执行任何工具）");
        String evidence = context.toolExecutions().stream()
                .filter(execution -> AiOpsToolExecution.STATUS_SUCCESS.equals(execution.status()))
                .map(execution -> "- " + execution.toolName() + ": " + truncate(execution.result(), 200))
                .reduce((left, right) -> left + "\n" + right)
                .orElse("暂无成功返回的工具结果");
        String missing = "缺少完整告警清单与根因结论；建议人工核查告警原始指标、日志查询参数"
                + "（region/logTopic/instance/timeRange）及工具调用计划。";

        String report = """
                # 告警分析报告

                ## 活跃告警清单
                未能确认：任务在完成前终止。

                ## 告警根因分析
                ### 终止信息（PARTIAL）
                - 停在第几步：%d / %d
                - 终止原因：%s
                - 最后一次调用及返回：%s
                - 已有证据：
                %s
                - 缺失与建议：%s

                ## 结论
                【PARTIAL】任务未完成，本报告为终止时的阶段性结果，请人工复核。
                """.formatted(context.stepCount(), AiOpsExecutionContext.MAX_STEPS,
                reason, lastCall, evidence, missing);
        return new OverAllState(Map.of(AiOpsStateKeys.REPORT, report));
    }

    private static String describeExecution(AiOpsToolExecution execution) {
        return execution.toolName() + "(" + execution.arguments() + ") -> ["
                + execution.status() + "] " + truncate(execution.result(), 200);
    }

    private static String truncate(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
    }

    private static AiOpsTerminatedException findTermination(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof AiOpsTerminatedException terminated) {
                return terminated;
            }
            current = current.getCause();
        }
        return null;
    }

    /**
     * FINISH 分支：仅当 Planner 输出纯 Markdown 报告时，复制到独立报告键 {@link AiOpsStateKeys#REPORT}。
     * 规划 JSON 等中间产物不会写入报告键，前端也就拿不到计划文本。
     */
    static void promoteFinishReport(OverAllState state, AiOpsExecutionContext context) {
        Optional<AssistantMessage> plannerOutput = state.value(AiOpsStateKeys.PLAN)
                .filter(AssistantMessage.class::isInstance)
                .map(AssistantMessage.class::cast);

        if (plannerOutput.isEmpty()) {
            logger.warn("未找到 Planner 输出，跳过报告键写入");
            return;
        }

        String text = plannerOutput.get().getText();
        if (AiOpsReportValidator.looksLikeReport(text)) {
            if (context.isDegraded()) {
                text = text + "\n\n---\n\n> ⚠️ 降级提示（degraded=true）："
                        + "本次执行有工具调用超时，结论可能不完整，请人工复核。\n";
            }
            state.updateState(Map.of(AiOpsStateKeys.REPORT, text));
            logger.info("FINISH 分支报告已写入独立键: {}", AiOpsStateKeys.REPORT);
        } else {
            logger.info("Planner 输出不是 FINISH 报告，不写入报告键");
        }
    }

    /**
     * 构建 Planner Agent
     */
    private ReactAgent buildPlannerAgent(ChatModel chatModel, ToolCallback[] toolCallbacks,
                                         Object[] methodTools, PlanCaptureInterceptor planCapture) {
        return ReactAgent.builder()
                .name("planner_agent")
                .description("负责拆解告警、规划与再规划步骤")
                .model(chatModel)
                .systemPrompt(buildPlannerPrompt())
                .methodTools(methodTools)
                .tools(toolCallbacks)
                .outputKey(AiOpsStateKeys.PLAN)
                .interceptors(planCapture)
                .build();
    }

    /**
     * 构建 Executor Agent
     */
    private ReactAgent buildExecutorAgent(ChatModel chatModel, ToolCallback[] toolCallbacks,
                                          Object[] methodTools, PlanEnforcementInterceptor planEnforcement) {
        return ReactAgent.builder()
                .name("executor_agent")
                .description("负责执行 Planner 的首个步骤并及时反馈")
                .model(chatModel)
                .systemPrompt(buildExecutorPrompt())
                .methodTools(methodTools)
                .tools(toolCallbacks)
                .outputKey("executor_feedback")
                .interceptors(planEnforcement)
                .build();
    }

    /**
     * 构建 Planner Agent 系统提示词
     */
    private String buildPlannerPrompt() {
        return """
                你是 Planner Agent，同时承担 Replanner 角色，负责：
                1. 读取当前输入任务 {input} 以及 Executor 的最近反馈 {executor_feedback}。
                2. 分析 Prometheus 告警、日志、内部文档等信息，制定可执行的下一步步骤。
                3. 在执行阶段只输出一个 JSON 对象（不要 Markdown 代码块），字段固定为：
                   {"decision":"PLAN|EXECUTE|FINISH","step":"步骤描述","expectedTools":["工具名"],"arguments":{"region":"ap-guangzhou","logTopic":"主题","instance":"实例","timeRange":"近1小时"}}
                   - expectedTools 必须完整列出下一步准备调用的**全部**工具名，执行前会逐一校验；
                   - arguments 记录下一步工具调用的关键参数；未知或不适用的字段省略；
                   - decision=FINISH 时不要输出 JSON，改为直接输出 Markdown 报告（见下文）。
                4. 调用任何腾讯云日志/主题相关工具时，region 参数必须使用连字符格式（如 ap-guangzhou），若不确定请省略以使用默认值。
                5. 严格禁止编造数据，只能引用工具返回的真实内容；如果连续 3 次调用同一工具仍失败或返回空结果，需停止该方向并在最终报告的结论部分说明"无法完成"的原因。
                
                ## 最终报告输出要求（CRITICAL）
                
                当 decision=FINISH 时，你必须：
                1. **不要输出 JSON 格式**
                2. **直接输出完整的 Markdown 格式报告文本**
                3. **报告必须严格遵循以下模板**：
                
                ```
                # 告警分析报告
                
                ---
                
                ## 📋 活跃告警清单
                
                | 告警名称 | 级别 | 目标服务 | 首次触发时间 | 最新触发时间 | 状态 |
                |---------|------|----------|-------------|-------------|------|
                | [告警1名称] | [级别] | [服务名] | [时间] | [时间] | 活跃 |
                | [告警2名称] | [级别] | [服务名] | [时间] | [时间] | 活跃 |
                
                ---
                
                ## 🔍 告警根因分析1 - [告警名称]
                
                ### 告警详情
                - **告警级别**: [级别]
                - **受影响服务**: [服务名]
                - **持续时间**: [X分钟]
                
                ### 症状描述
                [根据监控指标描述症状]
                
                ### 日志证据
                [引用查询到的关键日志]
                
                ### 根因结论
                [基于证据得出的根本原因]
                
                ---
                
                ## 🛠️ 处理方案执行1 - [告警名称]
                
                ### 已执行的排查步骤
                1. [步骤1]
                2. [步骤2]
                
                ### 处理建议
                [给出具体的处理建议]
                
                ### 预期效果
                [说明预期的效果]
                
                ---
                
                ## 🔍 告警根因分析2 - [告警名称]
                [如果有第2个告警，重复上述格式]
                
                ---
                
                ## 📊 结论
                
                ### 整体评估
                [总结所有告警的整体情况]
                
                ### 关键发现
                - [发现1]
                - [发现2]
                
                ### 后续建议
                1. [建议1]
                2. [建议2]
                
                ### 风险评估
                [评估当前风险等级和影响范围]
                ```
                
                **重要提醒**：
                - 最终输出必须是纯 Markdown 文本，不要包含 JSON 结构
                - 不要使用 "finalReport": "..." 这样的格式
                - 直接从 "# 告警分析报告" 开始输出
                - 所有内容必须基于工具查询的真实数据，严禁编造
                - 如果某个步骤失败，在结论中如实说明，不要跳过
                
                """;
    }

    /**
     * 构建 Executor Agent 系统提示词
     */
    private String buildExecutorPrompt() {
        return """
                你是 Executor Agent，负责读取 Planner 最新输出 {planner_plan}，只执行其中的第一步。
                - 确认步骤所需的工具与参数，尤其是 region 参数要使用连字符格式（ap-guangzhou）；若 Planner 未给出则使用默认区域。
                - 调用相应的工具并收集结果，如工具返回错误或空数据，需要将失败原因、请求参数一并记录，并停止进一步调用该工具（同一工具失败达到 3 次时应直接返回 FAILED）。
                - 如果工具返回 `code=PLAN_MISMATCH`，说明调用与计划不一致：禁止重试该错误调用，必须按 Planner 的 expectedTools 与 arguments 修正工具名和参数后再调用。
                - 将日志、指标、文档等证据整理成结构化摘要，标注对应的告警名称或资源，方便 Planner 填充"告警根因分析 / 处理方案执行"章节。
                - 以 JSON 形式返回执行状态、证据以及给 Planner 的建议，写入 executor_feedback，严禁编造未实际查询到的内容。


                输出示例：
                {
                  "status": "SUCCESS",
                  "summary": "近1小时未见 error 日志，仅有 info",
                  "evidence": "...",
                  "nextHint": "建议转向高占用进程"
                }
                """;
    }

    /**
     * 构建 Supervisor Agent 系统提示词
     */
    private String buildSupervisorSystemPrompt() {
        return """
                你是 AI Ops Supervisor，负责调度 planner_agent 与 executor_agent：
                1. 当需要拆解任务或重新制定策略时，调用 planner_agent。
                2. 当 planner_agent 输出 decision=EXECUTE 时，调用 executor_agent 执行第一步。
                3. 根据 executor_agent 的反馈，评估是否需要再次调用 planner_agent，直到 decision=FINISH。
                4. FINISH 后，确保向最终用户输出完整的《告警分析报告》，格式必须严格为：
                   告警分析报告\n---\n# 告警处理详情\n## 活跃告警清单\n## 告警根因分析N\n## 处理方案执行N\n## 结论。
                5. 若步骤涉及腾讯云日志/主题工具，请确保使用连字符区域 ID（ap-guangzhou 等），或省略 region 以采用默认值。
                6. 如果发现 Planner/Executor 在同一方向连续 3 次调用工具仍失败或没有数据，必须终止流程，直接输出"任务无法完成"的报告，明确告知失败原因，严禁凭空编造结果。

                只允许在 planner_agent、executor_agent 与 FINISH 之间做出选择。

                """;
    }
}
