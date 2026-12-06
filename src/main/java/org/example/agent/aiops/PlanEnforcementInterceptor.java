package org.example.agent.aiops;

import com.alibaba.cloud.ai.graph.agent.interceptor.ToolCallHandler;
import com.alibaba.cloud.ai.graph.agent.interceptor.ToolCallRequest;
import com.alibaba.cloud.ai.graph.agent.interceptor.ToolCallResponse;
import com.alibaba.cloud.ai.graph.agent.interceptor.ToolInterceptor;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Executor 工具调用前的四道闸之一：计划校验 + 重复调用 + 单次工具超时。
 * <p>
 * 工具名白名单、与计划工具一致、关键参数一致，任一不满足都不执行真实工具，
 * 而是回灌 {@code code=PLAN_MISMATCH}；同工具同参数第二次直接拒绝；
 * 单次工具超过 5s 记为 degraded 并把超时结果交回 Planner。
 */
public class PlanEnforcementInterceptor extends ToolInterceptor {

    private static final Logger logger = LoggerFactory.getLogger(PlanEnforcementInterceptor.class);

    static final long DEFAULT_TOOL_TIMEOUT_MILLIS = 5_000L;

    private final AiOpsExecutionContext context;
    private final AiOpsPlanValidator validator;
    private final ObjectMapper objectMapper;
    private final ExecutorService toolExecutor;
    private final long toolTimeoutMillis;

    public PlanEnforcementInterceptor(AiOpsExecutionContext context,
                                      AiOpsPlanValidator validator,
                                      ObjectMapper objectMapper,
                                      ExecutorService toolExecutor) {
        this(context, validator, objectMapper, toolExecutor, DEFAULT_TOOL_TIMEOUT_MILLIS);
    }

    public PlanEnforcementInterceptor(AiOpsExecutionContext context,
                                      AiOpsPlanValidator validator,
                                      ObjectMapper objectMapper,
                                      ExecutorService toolExecutor,
                                      long toolTimeoutMillis) {
        this.context = context;
        this.validator = validator;
        this.objectMapper = objectMapper;
        this.toolExecutor = toolExecutor;
        this.toolTimeoutMillis = toolTimeoutMillis;
    }

    @Override
    public String getName() {
        return "aiops_plan_enforcement";
    }

    @Override
    public ToolCallResponse interceptToolCall(ToolCallRequest request, ToolCallHandler handler) {
        if (context.isTerminated()) {
            return ToolCallResponse.of(request.getToolCallId(), request.getToolName(),
                    terminatedPayload(request.getToolName(),
                            "任务已终止: " + context.terminationReason().orElse("计划校验失败")));
        }

        // 闸 4：整请求超时（工具调用前检查，避免超时后继续发起调用）
        if (context.isRequestTimedOut()) {
            String reason = "整请求超时(" + AiOpsExecutionContext.REQUEST_TIMEOUT_MILLIS + "ms)";
            context.markTerminated(reason);
            throw new AiOpsTerminatedException(reason);
        }

        // 闸 2 前置：执行前校验计划
        AiOpsPlanValidation validation = validator.validate(
                context.plan().orElse(null), request.getToolName(), request.getArguments());
        if (!validation.valid()) {
            int count = context.recordPlanMismatch();
            String payload = mismatchPayload(request.getToolName(),
                    validation.expected(), validation.actual(), validation.reason());
            context.recordToolExecution(new AiOpsToolExecution(request.getToolName(),
                    request.getArguments(), payload, AiOpsToolExecution.STATUS_PLAN_MISMATCH));
            logger.warn("计划校验不匹配(第 {}/{} 次): {}", count, AiOpsExecutionContext.MAX_PLAN_MISMATCHES,
                    validation.reason());

            if (count >= AiOpsExecutionContext.MAX_PLAN_MISMATCHES) {
                context.markTerminated(validation.reason());
                throw new AiOpsTerminatedException(payload);
            }
            return ToolCallResponse.of(request.getToolCallId(), request.getToolName(), payload);
        }

        // 闸 1：同工具同参数第二次拒绝执行
        String fingerprint = CallFingerprint.of(request.getToolName(), request.getArguments(), objectMapper);
        if (!context.markCallAttempted(fingerprint)) {
            String payload = duplicatePayload(request);
            context.recordToolExecution(new AiOpsToolExecution(request.getToolName(),
                    request.getArguments(), payload, AiOpsToolExecution.STATUS_DUPLICATE));
            logger.warn("拒绝重复工具调用: {} {}", request.getToolName(), request.getArguments());
            return ToolCallResponse.of(request.getToolCallId(), request.getToolName(), payload);
        }

        // 闸 2：单次工具超时 5s，超时记 degraded 并交回 Planner
        Future<ToolCallResponse> future = toolExecutor.submit(() -> handler.call(request));
        try {
            ToolCallResponse response = future.get(toolTimeoutMillis, TimeUnit.MILLISECONDS);
            context.recordToolExecution(new AiOpsToolExecution(request.getToolName(),
                    request.getArguments(), response.getResult(), AiOpsToolExecution.STATUS_SUCCESS));
            return response;
        } catch (TimeoutException e) {
            future.cancel(true);
            context.markDegraded();
            String payload = timeoutPayload(request);
            context.recordToolExecution(new AiOpsToolExecution(request.getToolName(),
                    request.getArguments(), payload, AiOpsToolExecution.STATUS_TIMEOUT));
            logger.warn("工具调用超时({}ms)，标记 degraded: {}", toolTimeoutMillis, request.getToolName());
            return ToolCallResponse.of(request.getToolCallId(), request.getToolName(), payload);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiOpsTerminatedException("工具调用被中断: " + request.getToolName());
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new IllegalStateException("工具调用失败: " + request.getToolName(), cause);
        }
    }

    private String duplicatePayload(ToolCallRequest request) {
        Map<String, Object> payload = basePayload("DUPLICATE_TOOL_CALL", request.getToolName(),
                "同工具同参数已执行过，拒绝重复调用");
        payload.put("arguments", request.getArguments());
        return toJson(payload);
    }

    private String timeoutPayload(ToolCallRequest request) {
        Map<String, Object> payload = basePayload("TOOL_TIMEOUT", request.getToolName(),
                "工具调用超过 " + toolTimeoutMillis + "ms，结果不可用（degraded）");
        payload.put("degraded", true);
        payload.put("arguments", request.getArguments());
        return toJson(payload);
    }

    private String terminatedPayload(String toolName, String reason) {
        return toJson(basePayload("TERMINATED", toolName, reason));
    }

    private String mismatchPayload(String toolName,
                                   Map<String, Object> expected,
                                   Map<String, Object> actual,
                                   String reason) {
        Map<String, Object> payload = basePayload("PLAN_MISMATCH", toolName, reason);
        payload.put("expected", expected);
        payload.put("actual", actual);
        return toJson(payload);
    }

    private static Map<String, Object> basePayload(String code, String toolName, String reason) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("code", code);
        payload.put("tool", toolName);
        payload.put("reason", reason);
        return payload;
    }

    private String toJson(Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            return "{\"code\":\"" + payload.get("code") + "\",\"reason\":\""
                    + String.valueOf(payload.get("reason")).replace("\"", "'") + "\"}";
        }
    }
}
