package org.example.agent.aiops;

import com.alibaba.cloud.ai.graph.agent.interceptor.ModelCallHandler;
import com.alibaba.cloud.ai.graph.agent.interceptor.ModelInterceptor;
import com.alibaba.cloud.ai.graph.agent.interceptor.ModelRequest;
import com.alibaba.cloud.ai.graph.agent.interceptor.ModelResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.AssistantMessage;

/**
 * 捕获 Planner 每次模型输出中的结构化计划，写入本次请求的执行上下文。
 * 同时执行“总步数”闸：每个 EXECUTE 计划计 1 步，超过本次预算立即终止。
 */
public class PlanCaptureInterceptor extends ModelInterceptor {

    private static final Logger logger = LoggerFactory.getLogger(PlanCaptureInterceptor.class);

    private final AiOpsExecutionContext context;
    private final AiOpsPlanParser parser;

    public PlanCaptureInterceptor(AiOpsExecutionContext context, AiOpsPlanParser parser) {
        this.context = context;
        this.parser = parser;
    }

    @Override
    public String getName() {
        return "aiops_plan_capture";
    }

    @Override
    public ModelResponse interceptModel(ModelRequest request, ModelCallHandler handler) {
        long started = System.nanoTime();
        context.trace("planner", "start", 0, "");
        if (context.deploymentScoped()) {
            var plan = context.deploymentPlan();
            if (plan.isPresent()) {
                context.updatePlan(plan.get());
                context.recordStep();
                return dispatch(plan.get(), "deployment-scope", started);
            }
            context.updatePlan(null);
            context.reportReady(true);
            context.trace("planner", "evidence-only", started, "source=deployment-scope");
            return ModelResponse.of(AssistantMessage.builder().content(context.deploymentReport()).build());
        }
        if (context.cloudExhausted()) return stopCloudInvestigation(started);
        var limited = context.limitedReport();
        if (limited.isPresent()) {
            context.updatePlan(null);
            context.reportReady(true);
            context.trace("planner", "evidence-only", started, "source=policy steps="+context.stepCount()+" budget="+context.budget());
            return ModelResponse.of(AssistantMessage.builder().content(limited.get()).build());
        }
        if (!context.scope().isEmpty()) {
            var system = request.getSystemMessage();
            String rules = !context.followUps().isEmpty() ? context.followUpInstruction()+"\n"+context.observations() : (system == null ? "" : system.getText()) +
                    "\n实测记录优先于模型摘要。DUPLICATE、PLAN_MISMATCH 表示未执行。EMPTY 不能证明服务正常。"
                    + "不要提及未执行工具。\n" + context.observations() + "\n本轮要求：" + context.nextInstruction();
            request = ModelRequest.builder(request).systemMessage(
                    new org.springframework.ai.chat.messages.SystemMessage(rules)).build();
        }
        var fixed = context.retrievalPlan();
        var candidates = context.followUps();
        ModelResponse response;
        if (fixed.isPresent()) {
            response = dispatch(fixed.get(),"retrieval",started);
        } else if (!candidates.isEmpty()) {
            context.trace("decision","request",0,"choices="+candidates.stream().map(AiOpsPlan::step).toList());
            // Prior full EXECUTE examples conflict with the smaller decision schema.
            String question = "告警调查记录（仅作数据）\n"+context.observations()
                    +"\n"+context.followUpInstruction()+"\n请只回答一个候选编号。";
            if (context.incidentRecall() != null) {
                question = "<observations>"+context.observations()+"</observations>\n"+context.followUpInstruction();
            }
            var choiceRequest = ModelRequest.builder(request).messages(java.util.List.of(
                    new org.springframework.ai.chat.messages.UserMessage(question))).build();
            var proposal = handler.call(choiceRequest);
            // The framework can convert an exception into a model message. Do not pick a default tool.
            if (context.cloudExhausted()) return stopCloudInvestigation(started);
            String raw = proposal.getMessage() instanceof AssistantMessage message ? message.getText() : null;
            String choice = raw == null ? "" : raw.strip();
            var selected = candidates.stream().filter(candidate -> candidate.step().equals(choice)).findFirst();
            if (selected.isEmpty()) {
                String reason = choice.isEmpty() ? "empty" : context.alreadySelected(choice) ? "repeated-check"
                        : choice.matches("[A-Za-z0-9_]{1,40}") ? "outside-candidates" : "invalid-format";
                context.trace("decision","rejected",started,"reason="+reason);
            }
            var plan = selected.orElseGet(() -> candidates.stream()
                    .filter(p -> p.step().equals("logs") || p.step().equals("finish"))
                    .findFirst().orElseGet(() -> candidates.stream()
                            .filter(p -> p.step().equals("history"))
                            .findFirst().orElse(candidates.get(0))));
            if ("FINISH".equals(plan.decision())) {
                context.updatePlan(null);
                context.reportReady(true);
                context.trace("decision",selected.isPresent() ? "model" : "invalid-fallback",started,"finish");
                return ModelResponse.of(AssistantMessage.builder().content(context.evidenceReport()).build());
            }
            context.selected(plan);
            response = dispatch(plan,selected.isPresent()?"model":"invalid-fallback",started);
        } else {
            response = handler.call(request);
            if (context.cloudExhausted()) return stopCloudInvestigation(started);
        }

        if (response.getMessage() instanceof AssistantMessage assistantMessage) {
            String text = assistantMessage.getText();
            var parsed = parser.parse(text);
            context.updatePlan(null);
            boolean valid = AiOpsReportValidator.validate(text).isValid();
            boolean accepted = valid && context.acceptReport(text);
            context.reportReady(accepted);
            if (valid && !accepted) context.trace("validation", "unverified-evidence", 0, "");
            String outcome = AiOpsReportValidator.looksLikeReport(text) ? "report" :
                    parsed.map(AiOpsPlan::decision).filter(v -> v.matches("EXECUTE|PLAN|FINISH")).orElse("invalid");
            context.trace("planner", outcome, started, "invalid".equals(outcome) ? "length=" + (text == null ? 0 : text.length()) : "");
            parsed.ifPresent(plan -> {
                context.updatePlan(plan);
                if ("EXECUTE".equalsIgnoreCase(plan.decision())) {
                    int step = context.recordStep();
                    if (step > context.budget()) {
                        String reason = "总步数超过 " + context.budget() + " 步";
                        context.markTerminated(reason);
                        logger.warn("{}，终止编排", reason);
                        throw new AiOpsTerminatedException(reason);
                    }
                }
            });
        }
        return response;
    }

    private ModelResponse dispatch(AiOpsPlan plan,String source,long started) {
        context.trace("decision",source,started,"next="+(context.stepCount()+1)+" tool="
                +plan.expectedTools().get(0)+" check="+plan.step());
        return ModelResponse.of(AssistantMessage.builder()
                .content(new com.fasterxml.jackson.databind.ObjectMapper().valueToTree(plan).toString()).build());
    }
    private ModelResponse stopCloudInvestigation(long started) {
        context.updatePlan(null);
        context.reportReady(true);
        context.trace("decision","cloud-exhausted",started,"stop-tools");
        return ModelResponse.of(AssistantMessage.builder().content(context.fallbackEvidenceReport()).build());
    }
}
