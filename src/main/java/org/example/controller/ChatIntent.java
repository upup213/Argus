package org.example.controller;

import java.time.Duration;
import java.util.Set;
import java.util.regex.Pattern;

/** Classifies a single Web message. Conversation history never grants field access. */
record ChatIntent(Kind kind, String target, String environment, String deployment, Duration window) {
    enum Kind { CONSULT, ASSET, INVESTIGATE, CLARIFY, GENERAL }

    private static final String ID = "[A-Za-z0-9_.-]{1,64}";
    private static final Pattern INVESTIGATION = Pattern.compile(
            "^查(?:一下)?\\s*(.{1,128}?)\\s*(?:最近|过去)\\s*([0-9]{1,2}|十)\\s*分钟(?:的情况)?"
            + "(?:\\s+环境=(" + ID + "))?(?:\\s+部署=(" + ID + "))?[？?]?$" );
    private static final Pattern ASSET = Pattern.compile("^(.{1,128}?)部署在哪(?:里|儿)?[？?]?$");
    private static final Pattern CONSULT = Pattern.compile(
            "^(.{1,450}?(?:怎么|如何)(?:排查|处理|诊断|定位)(?:[？?])?)(?:\\s+环境=(" + ID + "))?[？?]?$");
    private static final Pattern UNSAFE_TARGET = Pattern.compile(
            "不要|不用|别|无需|不必|不查|不想|禁止|取消|停止|以及|或者|还是|[、,，。；;！？?=\\r\\n\\t]");
    private static final Set<String> PRONOUNS = Set.of("它", "这个", "那个", "该服务", "该实例", "他们");

    static ChatIntent parse(String question) {
        String text = question.strip();
        var live = INVESTIGATION.matcher(text);
        if (live.matches()) {
            String target = cleanTarget(live.group(1));
            int minutes = "十".equals(live.group(2)) ? 10 : Integer.parseInt(live.group(2));
            if (target.isBlank() || PRONOUNS.contains(target) || UNSAFE_TARGET.matcher(target).find()
                    || live.group(3) == null || minutes < 1 || minutes > 60) return clarify();
            return new ChatIntent(Kind.INVESTIGATE, target, live.group(3), live.group(4), Duration.ofMinutes(minutes));
        }
        var asset = ASSET.matcher(text);
        if (asset.matches()) {
            String target = cleanTarget(asset.group(1));
            if (target.isBlank() || PRONOUNS.contains(target) || UNSAFE_TARGET.matcher(target).find()) return clarify();
            return new ChatIntent(Kind.ASSET, target, null, null, null);
        }
        var consult = CONSULT.matcher(text);
        if (consult.matches()) return new ChatIntent(Kind.CONSULT, consult.group(1), consult.group(2), null, null);
        if (text.startsWith("查") || text.contains("最近") || text.contains("过去") || text.contains("不要查")) return clarify();
        return new ChatIntent(Kind.GENERAL, null, null, null, null);
    }

    private static String cleanTarget(String text) {
        return text.strip().replaceFirst("^(?:我们的|这个|那个)\\s*(?=.+)", "").strip();
    }

    private static ChatIntent clarify() {
        return new ChatIntent(Kind.CLARIFY, null, null, null, null);
    }
}
