package org.example.agent.aiops;

/**
 * 报告提取失败原因，作为明确错误码返回给调用方。
 */
public enum AiOpsReportError {

    /** 报告键不存在或内容为空 */
    REPORT_EMPTY,

    /** 报告不是以规定的标题开头（例如误传了 JSON 计划） */
    REPORT_INVALID_HEADER,

    /** 报告缺少必需章节 */
    REPORT_MISSING_SECTION
}
