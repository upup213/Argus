package org.example.agent.aiops;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Executor 执行前的计划校验：白名单、计划工具名与关键参数一致性。
 */
public class AiOpsPlanValidator {

    private final Set<String> allowedTools;
    private final ObjectMapper objectMapper;

    public AiOpsPlanValidator(Set<String> allowedTools, ObjectMapper objectMapper) {
        this.allowedTools = Set.copyOf(allowedTools);
        this.objectMapper = objectMapper;
    }

    public AiOpsPlanValidation validate(AiOpsPlan plan, String toolName, String arguments) {
        Map<String, Object> actual = new LinkedHashMap<>();
        actual.put("tool", toolName);

        Map<String, Object> parsedArguments;
        try {
            parsedArguments = parseArguments(arguments);
        } catch (Exception e) {
            actual.put("arguments", arguments);
            return AiOpsPlanValidation.mismatch(
                    plan == null ? Map.of() : expectedOf(plan),
                    actual,
                    "工具参数不是合法 JSON");
        }
        actual.put("arguments", parsedArguments);

        if (plan == null) {
            return AiOpsPlanValidation.mismatch(Map.of(), actual, "未获取到结构化计划");
        }

        Map<String, Object> expected = expectedOf(plan);

        if (!allowedTools.contains(toolName)) {
            return AiOpsPlanValidation.mismatch(expected, actual, "工具不在白名单: " + toolName);
        }

        if (!plan.expectedTools().contains(toolName)) {
            return AiOpsPlanValidation.mismatch(expected, actual,
                    "工具与计划不一致，计划期望: " + plan.expectedTools());
        }

        for (Map.Entry<String, String> entry : plan.arguments().entrySet()) {
            String key = entry.getKey();
            if (!AiOpsPlanParser.KEY_PARAMETERS.contains(key)) {
                continue;
            }
            String planned = normalize(key, entry.getValue());
            if (planned.isBlank()) {
                continue;
            }
            String actualValue = normalize(key, parsedArguments.get(key));
            if (!planned.equals(actualValue)) {
                return AiOpsPlanValidation.mismatch(expected, actual,
                        "参数 " + key + " 与计划不一致，期望: " + planned + "，实际: " + actualValue);
            }
        }

        return AiOpsPlanValidation.ok();
    }

    private Map<String, Object> expectedOf(AiOpsPlan plan) {
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("tools", plan.expectedTools());
        expected.put("arguments", plan.arguments());
        return expected;
    }

    private Map<String, Object> parseArguments(String arguments) throws Exception {
        if (arguments == null || arguments.isBlank()) {
            return Map.of();
        }
        return objectMapper.readValue(arguments, new TypeReference<LinkedHashMap<String, Object>>() {
        });
    }

    private static String normalize(String key, Object value) {
        String text = value == null ? "" : String.valueOf(value).trim();
        if ("region".equals(key)) {
            return text.toLowerCase(Locale.ROOT);
        }
        return text;
    }
}
