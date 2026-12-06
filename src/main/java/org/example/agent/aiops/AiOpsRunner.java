package org.example.agent.aiops;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;

import java.util.Optional;

/**
 * AI Ops 编排执行接口。
 * <p>
 * 生产实现为 {@link SupervisorAiOpsRunner}；测试可提供按脚本返回固定结果的替身，
 * 从而在不访问真实模型与 MCP 工具的情况下验证行为。
 */
public interface AiOpsRunner {

    /**
     * 执行一次 AI Ops 编排。
     *
     * @param request 任务上下文、模型与工具
     * @return 执行状态（编排无结果时为空）
     * @throws GraphRunnerException 如果 Agent 执行失败
     */
    Optional<OverAllState> run(AiOpsRequest request) throws GraphRunnerException;
}
