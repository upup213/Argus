package org.example.agent.aiops;

/**
 * AI Ops 执行状态中的键名。
 * <p>
 * 规划过程中的中间 JSON 与最终 Markdown 报告必须分开存放，避免计划文本被当成报告输出给前端。
 */
public final class AiOpsStateKeys {

    /** Planner 的过程输出（规划 JSON / 最终报告草稿） */
    public static final String PLAN = "planner_plan";

    /** 仅在 FINISH 分支写入的最终告警分析报告 */
    public static final String REPORT = "aiops_report";

    private AiOpsStateKeys() {
    }
}
