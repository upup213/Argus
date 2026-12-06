package org.example.agent.aiops;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 单次 AI Ops 请求的执行上下文（四道闸共用）。
 * <p>
 * 每次请求新建，禁止使用静态变量；计划、步数、违规计数、工具记录与终止状态都在这里维护。
 */
public class AiOpsExecutionContext {

    /** 连续计划不匹配达到该次数即终止 */
    public static final int MAX_PLAN_MISMATCHES = 2;

    /** 总步数上限（planner→executor 计 1 步） */
    public static final int MAX_STEPS = 6;

    /** 整请求超时（毫秒） */
    public static final long REQUEST_TIMEOUT_MILLIS = 60_000L;

    /** 保留的工具调用记录上限，避免长请求撑大内存 */
    private static final int MAX_TOOL_RECORDS = 20;

    private final long startedAtNanos;
    private volatile AiOpsPlan plan;
    private final AtomicInteger planMismatchCount = new AtomicInteger();
    private final AtomicInteger stepCount = new AtomicInteger();
    private final Set<String> attemptedCallHashes = ConcurrentHashMap.newKeySet();
    private final CopyOnWriteArrayList<AiOpsToolExecution> toolExecutions = new CopyOnWriteArrayList<>();
    private volatile boolean degraded;
    private volatile boolean terminated;
    private volatile String terminationReason;

    public AiOpsExecutionContext() {
        this(System.nanoTime());
    }

    /**
     * 允许测试注入起始时间，用于验证整请求超时闸。
     */
    AiOpsExecutionContext(long startedAtNanos) {
        this.startedAtNanos = startedAtNanos;
    }

    public void updatePlan(AiOpsPlan plan) {
        this.plan = plan;
    }

    public Optional<AiOpsPlan> plan() {
        return Optional.ofNullable(plan);
    }

    /**
     * 记录一次计划不匹配，返回累计次数。
     */
    public int recordPlanMismatch() {
        return planMismatchCount.incrementAndGet();
    }

    public int planMismatchCount() {
        return planMismatchCount.get();
    }

    /**
     * 记录一个执行步，返回累计步数。
     */
    public int recordStep() {
        return stepCount.incrementAndGet();
    }

    public int stepCount() {
        return stepCount.get();
    }

    /**
     * 登记一次准备执行的工具调用；重复调用返回 false。
     */
    public boolean markCallAttempted(String callHash) {
        return attemptedCallHashes.add(callHash);
    }

    public boolean isRequestTimedOut() {
        return isRequestTimedOut(REQUEST_TIMEOUT_MILLIS);
    }

    boolean isRequestTimedOut(long timeoutMillis) {
        long elapsedNanos = System.nanoTime() - startedAtNanos;
        return elapsedNanos >= TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
    }

    public void markDegraded() {
        this.degraded = true;
    }

    public boolean isDegraded() {
        return degraded;
    }

    public void recordToolExecution(AiOpsToolExecution execution) {
        if (toolExecutions.size() < MAX_TOOL_RECORDS) {
            toolExecutions.add(execution);
        }
    }

    public List<AiOpsToolExecution> toolExecutions() {
        return List.copyOf(toolExecutions);
    }

    public Optional<AiOpsToolExecution> lastToolExecution() {
        return toolExecutions.isEmpty()
                ? Optional.empty()
                : Optional.of(toolExecutions.get(toolExecutions.size() - 1));
    }

    public void markTerminated(String reason) {
        this.terminationReason = reason;
        this.terminated = true;
    }

    public boolean isTerminated() {
        return terminated;
    }

    public Optional<String> terminationReason() {
        return Optional.ofNullable(terminationReason);
    }
}
