package org.example.agent.aiops;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;

/**
 * AI Ops 单次执行的请求上下文。
 * 把「任务上下文 + 模型 + 工具」打包传入，便于替换真实编排实现。
 */
public record AiOpsRequest(
        ChatModel chatModel,
        ToolCallback[] toolCallbacks,
        String taskPrompt, AiOpsExecutionContext context) {
    public AiOpsRequest(ChatModel model, ToolCallback[] tools, String prompt) {
        this(model, tools, prompt, new AiOpsExecutionContext());
    }
}
