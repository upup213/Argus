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
 * 同时执行“总步数”闸：每个 EXECUTE 计划计 1 步，超过 6 步立即终止。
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
        ModelResponse response = handler.call(request);
        if (response.getMessage() instanceof AssistantMessage assistantMessage) {
            parser.parse(assistantMessage.getText()).ifPresent(plan -> {
                context.updatePlan(plan);
                if ("EXECUTE".equalsIgnoreCase(plan.decision())) {
                    int step = context.recordStep();
                    if (step > AiOpsExecutionContext.MAX_STEPS) {
                        String reason = "总步数超过 " + AiOpsExecutionContext.MAX_STEPS + " 步";
                        context.markTerminated(reason);
                        logger.warn("{}，终止编排", reason);
                        throw new AiOpsTerminatedException(reason);
                    }
                }
            });
        }
        return response;
    }
}
