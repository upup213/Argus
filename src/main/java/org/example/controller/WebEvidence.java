package org.example.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.agent.aiops.AiOpsExecutionContext;
import org.example.agent.tool.AssetMetricCatalog;
import org.example.agent.tool.LogQueryProvider;
import org.example.asset.AssetApi.ChatAccess;
import org.example.asset.DeploymentInvestigation;
import org.example.asset.OperationTask;
import org.example.controller.InvestigationScope.*;
import org.example.controller.WebInvestigation.Task;
import org.example.service.AiOpsService;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.TimeUnit;

@Service
@ConditionalOnProperty(name="alerting.enabled",havingValue="true")
class WebEvidence {
    private final AssetMetricCatalog catalog;
    private final Optional<LogQueryProvider> logs;
    private final ObjectMapper mapper;
    private final AiOpsService service;
    private final ChatModel model;
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger(WebEvidence.class);

    WebEvidence(AssetMetricCatalog catalog, Optional<LogQueryProvider> logs, ObjectMapper mapper,
                AiOpsService service, @Qualifier("aiOpsChatModel") ChatModel model) {
        this.catalog=catalog;
        this.logs=logs;
        this.mapper=mapper;
        this.service=service;
        this.model=model;
    }

    String collect(ChatAccess access,String session,Task task,Group group,Target target) {
        long deadline=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(task.budgetMillis());
        var targets=group==null ? List.of(target) : group.members().stream().map(Event::target).distinct().toList();
        var out=new StringBuilder("## 只读调查 · ").append(task.env()).append("\n\n")
                .append(task.start()).append(" 至 ").append(task.end()).append("\n\n");
        if (group==null) out.append(task.field()==WebInvestigation.Field.INCIDENT
                ? "未选择具体事件，仅核对已明确的部署。\n" : "未定位到唯一匹配的告警，按部署取证。\n");
        else for (var e:group.members()) out.append("- ").append(e.name()).append(" · ").append(e.id())
                .append(" · ").append(e.target().id()).append(" · ").append(e.at()).append("\n");
        for (int i=0;i<targets.size();i++) {
            long remaining=TimeUnit.NANOSECONDS.toMillis(deadline-System.nanoTime());
            if (i>=3 || remaining<1000) {
                out.append("\n调查预算已用完，其余部署尚未核实。\n");
                break;
            }
            Target t=targets.get(i);
            var event=group==null ? null : group.members().stream().filter(e -> e.target().equals(t)).findFirst().orElseThrow();
            var op=new OperationTask(DeploymentInvestigation.Source.WEB,access.actor(),OperationTask.correlationId(),
                    session,event==null ? null : event.id(),OperationTask.Intent.RCA,task.env(),t.service(),t.id(),
                    task.start(),task.end());
            op.require(OperationTask.Scope.DEPLOYMENT_EVIDENCE);
            out.append("\n### ").append(t.id()).append("\n\n");
            var labels=mapper.createObjectNode().put("environment",task.env()).put("job",t.job())
                    .put("instance",t.instance()).put("service",t.service()).put("deployment",t.id());
            var tools=catalog.webTools(labels,task.start(),task.end(),logs,
                    () -> access.pinned(task.env(),t.service(),t.id(),true)!=null && System.nanoTime()<deadline);
            if (tools.isEmpty()) {
                out.append("没有与当前部署版本一致的授权取证配置，未查询现场。\n");
                continue;
            }
            var bound=tools.get().metrics();
            Map<String,String> window=Map.of("instance",t.instance(),"start",bound.start().toString(),"end",task.end().toString());
            var context=new AiOpsExecutionContext((stage,status,round,started,detail) -> {
                if (stage.equals("decision") || stage.equals("routing"))
                    LOG.info("web_investigation task={} stage={} outcome={} round={}",task.id(),stage,status,round);
            },window);
            context.bindMetrics(bound);
            tools.get().probe().ifPresent(context::bindProbe);
            String goal=task.goal()+" 部署="+t.id()+" 事件="+(group==null ? "无" :
                    group.members().stream().map(Event::name).distinct().limit(10).toList());
            context.investigateWeb(goal);
            context.limitInvestigationTime(remaining/(Math.min(targets.size(),3)-i),() -> System.nanoTime()>=deadline);
            try {
                service.executeAiOpsAnalysis(model,new ToolCallback[0],goal,context);
            } catch (Exception failure) {
                LOG.warn("web_investigation task={} incomplete={}",task.id(),failure.getClass().getSimpleName());
                out.append("调查中断，仅保留已核实的证据。\n");
            }
            if (access.pinned(task.env(),t.service(),t.id(),true)==null)
                return "部署已失效，调查终止。";
            if (!bound.start().equals(task.start())) out.append("部署版本生效后开始采样 · ").append(bound.start()).append("\n\n");
            // Only the interceptor's observed facts and server-owned conclusions reach the UI.
            for (String fact:context.verifiedObservations()) out.append("- ").append(fact).append("\n");
            if (!context.hasMetricSamples()) out.append("\n未取得有效指标样本。");
            if (context.probe()==null || !context.probe().hasLogs()) out.append("\n未配置可用日志绑定。");
            else if (context.verifiedObservations().stream().noneMatch(s -> s.contains("queryAssetEvidence logs ")))
                out.append("\n缺少日志证据。");
            if (context.isTerminated()) out.append("\n调查提前终止，证据不完整。");
            out.append("\n").append(context.webFindings()).append("\n");
        }
        return out.append("\n**结论**　现有证据不足以认定唯一根因。时间接近和依赖关系不能单独证明因果。").toString();
    }
}
