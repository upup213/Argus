package org.example.agent.aiops;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * 工具调用指纹：参数键排序、去空值、统一小写后做 SHA-256。
 * 用于“同工具同参数”重复调用闸。
 */
final class CallFingerprint {

    private CallFingerprint() {
    }

    static String of(String toolName, String arguments, ObjectMapper objectMapper) {
        Map<String, String> normalized = new TreeMap<>();
        try {
            Map<?, ?> parsed = objectMapper.readValue(arguments == null ? "{}" : arguments, Map.class);
            parsed.forEach((key, value) -> {
                if (key == null || value == null) {
                    return;
                }
                String name = String.valueOf(key).trim().toLowerCase(Locale.ROOT);
                String text = String.valueOf(value).trim().toLowerCase(Locale.ROOT);
                if (!name.isEmpty() && !text.isEmpty()) {
                    normalized.put(name, text);
                }
            });
        } catch (Exception e) {
            normalized.put("_raw_", arguments == null ? "" : arguments.trim().toLowerCase(Locale.ROOT));
        }

        String canonical = toolName.trim().toLowerCase(Locale.ROOT) + "|" + normalized;
        return sha256(canonical);
    }

    private static String sha256(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            return Integer.toHexString(text.hashCode());
        }
    }
}
