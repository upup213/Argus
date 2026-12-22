package org.example.service;

import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import org.example.common.RequestEvidence;
import com.alibaba.cloud.ai.graph.agent.interceptor.*;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import org.example.agent.tool.DateTimeTools;
import org.example.common.session.SessionStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;

import java.util.List;

/**
 * 聊天服务
 * 封装 ReactAgent 对话的公共逻辑，包括模型创建、系统提示词构建、Agent 配置等
 */
@Service
public class ChatService {

    private static final Logger logger = LoggerFactory.getLogger(ChatService.class);

    @Autowired
    private DateTimeTools dateTimeTools;

    @Autowired(required = false)
    private ToolCallbackProvider tools;

    @Autowired
    private MeterRegistry meterRegistry;

    @Value("${spring.ai.dashscope.api-key}")
    private String dashScopeApiKey;

    /**
     * 创建 DashScope API 实例
     */
    public DashScopeApi createDashScopeApi() {
        return DashScopeApi.builder()
                .apiKey(dashScopeApiKey)
                .build();
    }

    /**
     * 创建 ChatModel
     * @param temperature 控制随机性 (0.0-1.0)
     * @param maxToken 最大输出长度
     * @param topP 核采样参数
     */
    public DashScopeChatModel createChatModel(DashScopeApi dashScopeApi, double temperature, int maxToken, double topP) {
        return DashScopeChatModel.builder()
                .dashScopeApi(dashScopeApi)
                .defaultOptions(DashScopeChatOptions.builder()
                        .withModel(DashScopeChatModel.DEFAULT_MODEL_NAME)
                        .withTemperature(temperature)
                        .withMaxToken(maxToken)
                        .withTopP(topP)
                        .build())
                .build();
    }

    /**
     * 创建标准对话 ChatModel（默认参数）
     */
    public DashScopeChatModel createStandardChatModel(DashScopeApi dashScopeApi) {
        return createChatModel(dashScopeApi, 0.7, 2000, 0.9);
    }

    /**
     * 构建系统提示词（包含历史消息）
     * @param history 历史消息列表
     * @return 完整的系统提示词
     */
    public String buildSystemPrompt(List<SessionStore.MessageEntry> history) {
        StringBuilder systemPromptBuilder = new StringBuilder();
        
        systemPromptBuilder.append("你是一个通用助手。可以使用 getCurrentDateTime 查询时间。不要声称已读取内部资料、部署、监控或日志。\n");

        // 添加历史消息
        if (!history.isEmpty()) {
            systemPromptBuilder.append("--- 对话历史 ---\n");
            for (SessionStore.MessageEntry msg : history) {
                String role = msg.getRole();
                String content = msg.getContent();
                if ("user".equals(role)) {
                    systemPromptBuilder.append("用户: ").append(content).append("\n");
                } else if ("assistant".equals(role)) {
                    systemPromptBuilder.append("助手: ").append(content).append("\n");
                }
            }
            systemPromptBuilder.append("--- 对话历史结束 ---\n\n");
        }
        
        systemPromptBuilder.append("请基于以上对话历史，回答用户的新问题。");
        
        return systemPromptBuilder.toString();
    }

    /** Legacy Supervisor tool registration. Web chat does not use this list. */
    public Object[] buildMethodToolsArray(Object clock, Object documents, Object metrics, Object logs) {
        return logs == null ? new Object[]{clock, documents, metrics} : new Object[]{clock, documents, metrics, logs};
    }

    /**
     * 获取工具回调列表，mcp服务提供的工具
     */
    public ToolCallback[] getToolCallbacks() {
        return tools == null ? new ToolCallback[0] : tools.getToolCallbacks();
    }

    /**
     * 记录可用工具列表：mcp服务提供的工具
     */
    public void logAvailableTools() {
        ToolCallback[] toolCallbacks = getToolCallbacks();
        logger.info("可用工具列表:");
        for (ToolCallback toolCallback : toolCallbacks) {
            logger.info(">>> {}", toolCallback.getToolDefinition().name());
        }
    }

    /**
     * 创建 ReactAgent
     * @param chatModel 聊天模型
     * @param systemPrompt 系统提示词
     * @return 配置好的 ReactAgent
     */
    public ReactAgent createReactAgent(DashScopeChatModel chatModel, String systemPrompt) {
        var scope = RequestEvidence.capture();
        var builder = ReactAgent.builder()
                .name("intelligent_assistant")
                .model(RequestEvidence.observe(chatModel, RequestEvidence.Entry.MODEL))
                .systemPrompt(systemPrompt)
                .methodTools(dateTimeTools);
        builder.interceptors(new ToolInterceptor() {
            @Override public String getName() { return "generalChatToolScope"; }
            @Override public ToolCallResponse interceptToolCall(ToolCallRequest request, ToolCallHandler handler) {
                if (!allowedGeneralChatTool(request.getToolName(), request.getArguments()))
                    return ToolCallResponse.of(request.getToolCallId(), request.getToolName(), "{\"status\":\"DENIED\"}");
                return RequestEvidence.invoke(scope, () -> handler.call(request));
            }
        });
        return builder.build();
    }

    static boolean allowedGeneralChatTool(String tool, String arguments) {
        if (!"getCurrentDateTime".equals(tool) || arguments == null) return false;
        try {
            var value = CHAT_TOOL_JSON.readTree(arguments);
            return value != null && value.isObject() && value.isEmpty();
        } catch (com.fasterxml.jackson.core.JsonProcessingException invalid) {
            return false;
        }
    }

    private static final com.fasterxml.jackson.databind.ObjectMapper CHAT_TOOL_JSON =
            new com.fasterxml.jackson.databind.ObjectMapper().enable(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    /**
     * 执行 ReactAgent 对话（非流式）
     * <p>
     * Protected by Resilience4j rate limiter (8 req/s per instance).
     *
     * @param agent ReactAgent 实例
     * @param question 用户问题
     * @return AI 回复
     */
    @RateLimiter(name = "llm")
    public String executeChat(ReactAgent agent, String question) throws GraphRunnerException {
        logger.info("执行 ReactAgent.call() - 自动处理工具调用");
        Timer.Sample sample = Timer.start(meterRegistry);
        Counter c = meterRegistry.counter("argus.llm.calls", "endpoint", "chat");
        try {
            var response = agent.call(question);
            String answer = response.getText();
            logger.info("ReactAgent 对话完成，答案长度: {}", answer.length());
            return answer;
        } finally {
            sample.stop(Timer.builder("argus.llm.latency")
                    .tag("endpoint", "chat")
                    .register(meterRegistry));
            c.increment();
        }
    }
}
