package org.example.agent.aiops;

import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 阶段 4 替身工具：记录真实执行次数，可选择模拟耗时。
 */
class CountingToolCallback implements ToolCallback {

    private final String name;
    private final long delayMillis;
    private final AtomicInteger executions = new AtomicInteger();

    CountingToolCallback(String name) {
        this(name, 0);
    }

    CountingToolCallback(String name, long delayMillis) {
        this.name = name;
        this.delayMillis = delayMillis;
    }

    @Override
    public ToolDefinition getToolDefinition() {
        return ToolDefinition.builder()
                .name(name)
                .description("阶段 4 测试用工具: " + name)
                .inputSchema("{\"type\":\"object\",\"properties\":{}}")
                .build();
    }

    @Override
    public String call(String toolInput) {
        executions.incrementAndGet();
        if (delayMillis > 0) {
            try {
                Thread.sleep(delayMillis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return name + ":ok:" + toolInput;
    }

    int executions() {
        return executions.get();
    }
}
