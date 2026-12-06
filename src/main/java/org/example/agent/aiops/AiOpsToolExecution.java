package org.example.agent.aiops;

/**
 * 一次工具调用的执行记录，用于终止时还原“最后一次调用及返回”和“已有证据”。
 */
public record AiOpsToolExecution(String toolName, String arguments, String result, String status) {

    public static final String STATUS_SUCCESS = "SUCCESS";
    public static final String STATUS_TIMEOUT = "TIMEOUT";
    public static final String STATUS_DUPLICATE = "DUPLICATE";
    public static final String STATUS_PLAN_MISMATCH = "PLAN_MISMATCH";
}
