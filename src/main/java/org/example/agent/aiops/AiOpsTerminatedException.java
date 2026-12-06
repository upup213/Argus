package org.example.agent.aiops;

/**
 * 计划校验连续失败达到阈值时抛出，用于中断当前编排并产出 PARTIAL 报告。
 */
public class AiOpsTerminatedException extends RuntimeException {

    public AiOpsTerminatedException(String message) {
        super(message);
    }
}
