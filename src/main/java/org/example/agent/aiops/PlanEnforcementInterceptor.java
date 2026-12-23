package org.example.agent.aiops;

import com.alibaba.cloud.ai.graph.agent.interceptor.ToolCallHandler;
import com.alibaba.cloud.ai.graph.agent.interceptor.ToolCallRequest;
import com.alibaba.cloud.ai.graph.agent.interceptor.ToolCallResponse;
import com.alibaba.cloud.ai.graph.agent.interceptor.ToolInterceptor;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.example.common.RequestEvidence;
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

    private final RequestEvidence evidence = RequestEvidence.capture();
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
        long start = System.nanoTime();
        String tool = request.getToolName();
        context.trace("executor", "start", 0, tool);
        try {
            ToolCallResponse response = execute(request, handler);
            String outcome = context.lastToolExecution().map(AiOpsToolExecution::status).orElse("NO_RESULT");
            String detail = tool;
            try {
                var data = objectMapper.readTree(response.getResult());
                if (data.has("status") && data.path("status").asText().matches("[A-Z_0-9]{1,32}"))
                    outcome = data.path("status").asText();
                if ("queryAssetEvidence".equals(tool)) {
                    String operation = objectMapper.readTree(request.getArguments()).path("operation").asText();
                    if (context.probe()!=null && context.probe().choices().containsKey(operation))
                        detail += " "+operation+" "+data.path("summary").asText("未取得有效证据");
                }
                if (context.deploymentScoped() && DeploymentAlertTool.NAME.equals(tool)) {
                    context.deploymentObservation(outcome, data);
                    int count = data.path("sampleCount").asInt(-1);
                    long successful = data.path("successful").asLong(-1);
                    if ("OK".equals(outcome) && count > 0 && successful >= 0 && successful <= count)
                        detail += " successful=" + successful + " samples=" + count;
                }
                if ("queryPrometheusAlerts".equals(tool) && data.path("success").asBoolean() &&
                        data.path("alerts").isArray()) {
                    outcome = data.path("alerts").isEmpty() ? "EMPTY" : "OK";
                }
                if ("queryInternalDocs".equals(tool)) detail+=" ref="+data.path("ref").asText("none");
                if (org.example.alert.IncidentRecallTool.NAME.equals(tool)) {
                    context.recalled(data);
                    detail += " cases=" + data.path("cases").size();
                }
                if (data.has("samples")) {
                    String metric = objectMapper.readTree(request.getArguments()).path("metric").asText();
                    if (metric.matches("[A-Z0-9_]{1,48}")) detail += " metric=" + metric;
                    var points = data.path("samples");
                    var stats = new java.util.DoubleSummaryStatistics();
                    points.forEach(point -> stats.accept(point.path("value").asDouble()));
                    if ("OK".equals(outcome) || "EMPTY".equals(outcome) || "NO_FINITE_DATA".equals(outcome))
                        context.sampled(metric,stats.getMin());
                    if ("OK".equals(outcome)) context.webSample(metric,stats.getMin(),stats.getMax());
                    detail += " samples=" + points.size();
                    if (!points.isEmpty()) detail += " min=" + stats.getMin() + " max=" + stats.getMax()
                            + " last=" + points.get(points.size()-1).path("value").asDouble();
                }
                if (data.path("rows").isArray()) {
                    detail += " liveRows=" + data.path("rows").size();
                    var row = data.path("rows").path(0);
                    if ("OK".equals(outcome) && row.path("kind").asText().matches("MDL|INNODB|TX|SLOW"))
                        detail += " kind="+row.path("kind").asText()+" thread="+row.path("thread").asLong()
                                +" count="+row.path("count").asLong()+" millis="+row.path("millis").asLong();
                }
                if ("inspectLogFile".equals(tool)) {
                    context.trace("log-query","size",0,"summaryChars="+response.getResult().length());
                    String op=objectMapper.readTree(request.getArguments()).path("operation").asText();
                    String summary=data.path("summary").asText("");
                    if (LogWorkspace.OPERATIONS.contains(op) && summary.matches("[A-Za-z0-9,= ]{0,384}"))
                        detail+=" operation="+op+" "+summary;
                }
                if (data.has("sampleRows")) {
                    detail+=" rows="+data.path("sampleRows").asInt();
                    if (data.path("truncated").asBoolean()) detail+=" truncated=true";
                    if (data.path("timeout").asBoolean()) detail+=" HIKARI_TIMEOUT";
                }
                if (data.has("entries")) {
                    detail += " rows=" + data.path("entries").size();
                    if ("OK".equals(outcome) && (tool.startsWith("queryLog") || tool.equals("queryErrorLogs"))) {
                        for (var entry : data.path("entries")) {
                            String message = entry.path("message").asText("");
                            context.captureExceptionTypes(message);
                            if (message.contains("SQLTransientConnectionException") && message.contains("Connection is not available")
                                    && message.contains("timed out") && !detail.endsWith(" HIKARI_TIMEOUT"))
                                detail += " HIKARI_TIMEOUT";
                        }
                    }
                }
            } catch (Exception ignored) { /* Plain text tools have no structured status. */ }
            if (!"queryInternalDocs".equals(tool) && !org.example.alert.IncidentRecallTool.NAME.equals(tool)) context.observe(tool, outcome, outcome + " " + detail);
            context.trace("executor", outcome, start, detail);
            return response;
        } catch (RuntimeException e) {
            context.trace("executor", "failed", start, e.getClass().getSimpleName());
            throw e;
        }
    }

    private ToolCallResponse execute(ToolCallRequest request, ToolCallHandler handler) {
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
        if (validation.valid() && context.deploymentScoped()) {
            try {
                if (!context.permitsDeploymentTool(request.getToolName(), objectMapper.readTree(request.getArguments())))
                    validation = AiOpsPlanValidation.mismatch(Map.of(), Map.of(), "outside deployment alert scope");
            } catch (Exception invalid) {
                validation = AiOpsPlanValidation.mismatch(Map.of(), Map.of(), "invalid arguments");
            }
        } else if (validation.valid() && !context.scope().isEmpty()) {
            try {
                var args = objectMapper.readTree(request.getArguments());
                boolean metric = "queryMetricRange".equals(request.getToolName());
                boolean scopedLogs = context.scope().containsKey("businessTraceId");
                boolean logs = scopedLogs ? "queryLogsByTraceId".equals(request.getToolName())
                        : java.util.Set.of("queryLogs", "queryErrorLogs").contains(request.getToolName());
                if (!context.allowedProbe(request.getToolName(),args) && !context.allowedRecall(request.getToolName(),args) && !context.allowedDocs(request.getToolName(),args) && !context.allowedInspection(request.getToolName(),args) && !context.allowedDatabaseCall(request.getToolName(),args) && (!(metric || logs) || context.scope().entrySet().stream()
                        .filter(e -> !metric || !e.getKey().equals("businessTraceId"))
                        .anyMatch(e -> !e.getValue().equals(args.path(e.getKey()).asText())))) {
                    validation = AiOpsPlanValidation.mismatch(Map.of(), Map.of(), "outside alert scope");
                }
            } catch (Exception invalid) {
                validation = AiOpsPlanValidation.mismatch(Map.of(), Map.of(), "invalid arguments");
            }
        }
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
            logger.warn("拒绝重复工具调用: {}", request.getToolName());
            return ToolCallResponse.of(request.getToolCallId(), request.getToolName(), payload);
        }

        // 闸 2：单次工具超时 5s，超时记 degraded 并交回 Planner
        context.chargeTool();
        Future<ToolCallResponse> future = toolExecutor.submit(() -> RequestEvidence.within(evidence, () -> handler.call(request)));
        try {
            ToolCallResponse response = future.get(toolTimeoutMillis, TimeUnit.MILLISECONDS);
            if (context.automatic() && "queryInternalDocs".equals(request.getToolName())) {
                response = ToolCallResponse.of(request.getToolCallId(),request.getToolName(),compactGuide(response.getResult()));
            }
            if (context.workspace()!=null && (request.getToolName().startsWith("queryLog")
                    || request.getToolName().equals("queryErrorLogs"))) {
                response = ToolCallResponse.of(request.getToolCallId(),request.getToolName(),compactLogs(response.getResult()));
            }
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

    // Compact before both the execution ledger and ReactAgent receive the result.
    String compactGuide(String payload) {
        try {
            var results = objectMapper.readTree(payload);
            if (results.isTextual()) results = objectMapper.readTree(results.asText());
            if (results.isArray()) {
                String bestRef = "";
                String bestText = "";
                for (var row : results) {
                    String ref = row.path("ref").asText("");
                    String text = row.path("content").asText("").strip();
                    if (!ref.matches("[A-Za-z0-9_-]{1,128}[.]md#[0-9]+") || !text.startsWith("Runbook ")) continue;
                    boolean exact = text.startsWith("Runbook " + context.alertName() + " ");
                    if (!exact && (!bestRef.isEmpty() || !context.matchesMetric(text))) continue;
                    bestRef = ref;
                    bestText = text.substring(0, Math.min(text.length(),600));
                    if (exact) break;
                }
                if (!bestRef.isEmpty()) {
                    context.guidance(bestText);
                    return objectMapper.createObjectNode().put("status","OK").put("ref",bestRef).toString();
                }
            }
            if (results.isArray() || "no_results".equals(results.path("status").asText()))
                return "{\"status\":\"EMPTY\"}";
        } catch (Exception ignored) {
            // Never pass retrieval errors or raw metadata into the model.
        }
        return "{\"status\":\"UNAVAILABLE\"}";
    }

    String compactLogs(String payload) {
        try {
            var data = objectMapper.readTree(payload);
            var rows = data.path("entries");
            String status = data.path("status").asText();
            if (!rows.isArray() || !status.matches("[A-Z_]{1,32}")) throw new IllegalArgumentException();
            boolean timeout = false;
            for (var row: rows) {
                String message = row.path("message").asText("");
                context.captureExceptionTypes(message);
                timeout |= message.contains("SQLTransientConnectionException")
                        && message.contains("Connection is not available") && message.contains("timed out");
            }
            String storage = rows.isEmpty() ? "SKIPPED" : context.workspace().store(rows);
            boolean partial = data.path("truncated").asBoolean();
            context.logSample(timeout && rows.size() <= 12);
            context.trace("log-window",!status.matches("OK|EMPTY") ? status : partial ? "PARTIAL" : "COMPLETE",0,
                    "pages="+data.path("pages").asInt()+" rows="+rows.size());
            String result = objectMapper.createObjectNode().put("status",status).put("sampleRows",rows.size())
                    .put("timeout",timeout).put("workspace",storage).put("truncated",partial).toString();
            context.trace("log-file",storage,0,"rows="+rows.size()+" rawChars="+payload.length()+" summaryChars="+result.length());
            return result;
        } catch (Exception invalid) {
            context.trace("log-file","INVALID",0,"");
            return "{\"status\":\"UNAVAILABLE\",\"sampleRows\":0}";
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
