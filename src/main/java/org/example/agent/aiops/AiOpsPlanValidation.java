package org.example.agent.aiops;

import java.util.Map;

/**
 * 计划校验结果；失败时携带 expected / actual / reason，用于回灌 Planer/Executor。
 */
public record AiOpsPlanValidation(
        boolean valid,
        Map<String, Object> expected,
        Map<String, Object> actual,
        String reason) {

    public static AiOpsPlanValidation ok() {
        return new AiOpsPlanValidation(true, Map.of(), Map.of(), null);
    }

    public static AiOpsPlanValidation mismatch(Map<String, Object> expected,
                                               Map<String, Object> actual,
                                               String reason) {
        return new AiOpsPlanValidation(false, expected, actual, reason);
    }
}
