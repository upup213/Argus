package org.example.agent.aiops;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 阶段 4 替身模型：按 Agent 角色与脚本顺序返回固定响应，全程不访问真实模型。
 * <p>
 * 角色通过系统提示词区分：Supervisor / Planner / Executor。
 */
class ScriptedChatModel implements ChatModel {

    enum Role {
        SUPERVISOR, PLANNER, EXECUTOR, UNKNOWN
    }

    private final Map<Role, Deque<ChatResponse>> scripts = new EnumMap<>(Role.class);
    private final List<Prompt> prompts = new ArrayList<>();
    private final AtomicInteger toolCallIds = new AtomicInteger();

    ScriptedChatModel supervisor(String agentName) {
        enqueue(Role.SUPERVISOR, text("{\"agent\":\"" + agentName + "\"}"));
        return this;
    }

    ScriptedChatModel planner(String text) {
        enqueue(Role.PLANNER, text(text));
        return this;
    }

    ScriptedChatModel executor(String text) {
        enqueue(Role.EXECUTOR, text(text));
        return this;
    }

    ScriptedChatModel executorToolCall(String toolName, String arguments) {
        enqueue(Role.EXECUTOR, toolCall(toolName, arguments));
        return this;
    }

    List<Prompt> prompts() {
        return prompts;
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        prompts.add(prompt);
        Role role = detect(prompt);
        Deque<ChatResponse> queue = scripts.get(role);
        if (queue == null || queue.isEmpty()) {
            return text(role == Role.SUPERVISOR ? "{\"agent\":\"FINISH\"}" : "");
        }
        return queue.poll();
    }

    @Override
    public Flux<ChatResponse> stream(Prompt prompt) {
        return Flux.just(call(prompt));
    }

    private Role detect(Prompt prompt) {
        SystemMessage system = prompt.getSystemMessage();
        String text = system == null || system.getText() == null ? "" : system.getText();
        if (text.contains("AI Ops Supervisor")) {
            return Role.SUPERVISOR;
        }
        if (text.contains("你是 Planner Agent")) {
            return Role.PLANNER;
        }
        if (text.contains("你是 Executor Agent")) {
            return Role.EXECUTOR;
        }
        return Role.UNKNOWN;
    }

    private static ChatResponse text(String content) {
        return new ChatResponse(List.of(
                new Generation(AssistantMessage.builder().content(content).build())));
    }

    private ChatResponse toolCall(String toolName, String arguments) {
        AssistantMessage message = AssistantMessage.builder()
                .content("")
                .toolCalls(List.of(new AssistantMessage.ToolCall(
                        "call-" + toolCallIds.incrementAndGet(), "function", toolName, arguments)))
                .build();
        return new ChatResponse(List.of(new Generation(message)));
    }

    private void enqueue(Role role, ChatResponse response) {
        scripts.computeIfAbsent(role, key -> new ArrayDeque<>()).add(response);
    }
}
