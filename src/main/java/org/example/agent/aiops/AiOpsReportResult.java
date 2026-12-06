package org.example.agent.aiops;

/**
 * 报告提取结果：成功时携带报告文本，失败时携带明确错误码与说明。
 * <p>
 * 失败时 {@link #report()} 为空，调用方不得把原始文本透传给前端。
 */
public record AiOpsReportResult(String report, AiOpsReportError errorCode, String message) {

    public static AiOpsReportResult ok(String report) {
        return new AiOpsReportResult(report, null, null);
    }

    public static AiOpsReportResult failure(AiOpsReportError errorCode, String message) {
        return new AiOpsReportResult(null, errorCode, message);
    }

    public boolean isValid() {
        return errorCode == null;
    }
}
