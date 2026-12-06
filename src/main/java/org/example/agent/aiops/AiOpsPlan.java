package org.example.agent.aiops;

import java.util.List;
import java.util.Map;

/**
 * Planner 输出的结构化执行计划。
 */
public record AiOpsPlan(
        String decision,
        String step,
        List<String> expectedTools,
        Map<String, String> arguments) {

    public AiOpsPlan {
        expectedTools = expectedTools == null ? List.of() : List.copyOf(expectedTools);
        arguments = arguments == null ? Map.of() : Map.copyOf(arguments);
    }
}
