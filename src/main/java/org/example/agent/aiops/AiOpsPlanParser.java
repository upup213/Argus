package org.example.agent.aiops;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 从 Planner 的模型输出中解析结构化计划。
 * <p>
 * 只接受 JSON 对象；Markdown 报告或无法解析的文本一律忽略，避免污染当前计划。
 */
public class AiOpsPlanParser {

    /** 允许作为计划参数的关键字段 */
    static final List<String> KEY_PARAMETERS = List.of("region", "logTopic", "instance", "timeRange", "metric", "start", "end", "timestamp", "businessTraceId", "operation", "query");

    private final ObjectMapper objectMapper;

    public AiOpsPlanParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public Optional<AiOpsPlan> parse(String text) {
        if (text == null || text.isBlank() || AiOpsReportValidator.looksLikeReport(text)) {
            return Optional.empty();
        }

        String json = extractJsonObject(text);
        if (json == null) {
            return Optional.empty();
        }

        try {
            JsonNode root = objectMapper.readTree(json);
            if (root == null || !root.isObject()) {
                return Optional.empty();
            }

            String decision = textValue(root, "decision");
            if (decision == null || decision.isBlank()) {
                return Optional.empty();
            }

            return Optional.of(new AiOpsPlan(
                    decision,
                    textValue(root, "step"),
                    readExpectedTools(root),
                    readArguments(root)));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private static String extractJsonObject(String text) {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return null;
        }
        return text.substring(start, end + 1);
    }

    private static String textValue(JsonNode root, String field) {
        JsonNode node = root.get(field);
        return node == null || node.isNull() ? null : node.asText();
    }

    private static List<String> readExpectedTools(JsonNode root) {
        JsonNode toolsNode = root.get("expectedTools");
        if (toolsNode == null) {
            toolsNode = root.get("tools");
        }

        List<String> tools = new ArrayList<>();
        if (toolsNode != null && toolsNode.isArray()) {
            for (JsonNode item : toolsNode) {
                if (!item.isNull() && !item.asText().isBlank()) {
                    tools.add(item.asText());
                }
            }
        } else if (toolsNode != null && toolsNode.isTextual()) {
            tools.add(toolsNode.asText());
        }

        if (tools.isEmpty()) {
            String singleTool = textValue(root, "tool");
            if (singleTool != null && !singleTool.isBlank()) {
                tools.add(singleTool);
            }
        }
        return tools;
    }

    private static Map<String, String> readArguments(JsonNode root) {
        Map<String, String> arguments = new LinkedHashMap<>();
        JsonNode argumentsNode = root.get("arguments");
        if (argumentsNode != null && argumentsNode.isObject()) {
            argumentsNode.fields().forEachRemaining(entry -> {
                if (!entry.getValue().isNull()) {
                    arguments.put(entry.getKey(), entry.getValue().asText());
                }
            });
        }

        // 兼容模型把关键参数放在顶层的写法
        for (String key : KEY_PARAMETERS) {
            if (!arguments.containsKey(key)) {
                String value = textValue(root, key);
                if (value != null && !value.isBlank()) {
                    arguments.put(key, value);
                }
            }
        }
        return arguments;
    }
}
