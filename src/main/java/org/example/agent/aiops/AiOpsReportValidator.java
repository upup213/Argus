package org.example.agent.aiops;

import java.util.List;

/**
 * 告警分析报告校验：标题、必需章节与空内容。
 * <p>
 * 校验只针对报告键中的文本，不读取 Planner 的中间计划。
 */
public final class AiOpsReportValidator {

    public static final String TITLE = "# 告警分析报告";

    /** 报告必需章节（按 Planner 模板命名） */
    public static final List<String> REQUIRED_SECTIONS = List.of("活跃告警清单", "告警根因分析", "结论");

    private AiOpsReportValidator() {
    }

    /**
     * 判断 Planner 输出是否形如 FINISH 分支的 Markdown 报告。
     * 只有命中该形态才允许写入独立报告键，JSON 计划不会命中。
     */
    public static boolean looksLikeReport(String text) {
        return text != null && text.strip().startsWith(TITLE);
    }

    /**
     * 完整校验报告内容。
     *
     * @param text 报告键中的文本，可为 null
     * @return 成功时返回报告文本；失败时返回错误码，不携带原文
     */
    public static AiOpsReportResult validate(String text) {
        if (text == null || text.isBlank()) {
            return AiOpsReportResult.failure(AiOpsReportError.REPORT_EMPTY, "报告内容为空");
        }

        String report = text.strip();
        if (!report.startsWith(TITLE)) {
            return AiOpsReportResult.failure(AiOpsReportError.REPORT_INVALID_HEADER,
                    "报告未以 \"" + TITLE + "\" 开头");
        }

        for (String section : REQUIRED_SECTIONS) {
            if (!report.contains(section)) {
                return AiOpsReportResult.failure(AiOpsReportError.REPORT_MISSING_SECTION,
                        "报告缺少必需章节: " + section);
            }
        }

        return AiOpsReportResult.ok(report);
    }
}
