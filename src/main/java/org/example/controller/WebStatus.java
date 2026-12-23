package org.example.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.agent.tool.AssetMetricCatalog;
import org.example.agent.tool.PrometheusMetrics;
import org.example.asset.AssetApi.ChatAccess;
import org.example.asset.DeploymentInvestigation;
import org.example.asset.OperationTask;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/** A point-in-time status check never selects an incident or runs the RCA planner. */
@Service
@ConditionalOnProperty(name="alerting.enabled", havingValue="true")
class WebStatus {
    private final AssetMetricCatalog catalog;
    private final ObjectMapper mapper;
    private final WebFocus focus;

    WebStatus(AssetMetricCatalog catalog, ObjectMapper mapper, WebFocus focus) {
        this.catalog=catalog;
        this.mapper=mapper;
        this.focus=focus;
    }

    String check(ChatAccess access, String session, WebInvestigation.Task task, InvestigationScope.Target t,
                 WebFocus.Snapshot snapshot, boolean inherited) {
        String env=task.env();
        var match=access.pinned(env,t.service(),t.id(),true);
        if (match==null) return "部署已失效，请重新指定查询对象。";
        var binding=match.deployment().prometheus();
        if (binding==null) return "该部署未绑定 Prometheus，无法检查运行状态。";
        if (!binding.job().equals(t.job()) || !binding.instance().equals(t.instance())
                || inherited && !focus.current(access.actor(),session,snapshot))
            return "部署或会话目标已变化，请重新指定查询对象。";
        var ticket=inherited ? null : focus.beginIfUnchanged(access.actor(),session,snapshot);
        Duration window=Duration.between(task.start(),task.end());
        // After a user selects a deployment the relative window ends at resume time.
        Instant end=task.revision()==0 ? task.end() : Instant.now();
        var op=new OperationTask(DeploymentInvestigation.Source.WEB,access.actor(),OperationTask.correlationId(),
                session,null,OperationTask.Intent.STATUS,env,t.service(),t.id(),end.minus(window),end);
        op.require(OperationTask.Scope.DEPLOYMENT_HEALTH);
        var labels=mapper.createObjectNode().put("environment",env).put("service",t.service())
                .put("deployment",t.id()).put("job",t.job()).put("instance",t.instance());
        var tools=catalog.webTools(labels,op.start(),end,Optional.empty(),() -> {
            var current=access.pinned(env,t.service(),t.id(),true);
            return current!=null && binding.equals(current.deployment().prometheus());
        });
        String title="%s（环境 %s，部署 %s）".formatted(match.service().name(),env,t.id());
        if (tools.isEmpty()) return title+"没有与当前部署一致的授权监控配置，未查询现场。";
        var metrics=tools.get().metrics();
        var ids=metrics.listMetrics();
        String from=metrics.start().toString(), to=end.toString();
        String answer;
        if (ids.containsKey("COLLECTED") && ids.containsKey("HEALTHY")) {
            var collected=metrics.queryMetricRange("COLLECTED",t.instance(),from,to);
            var healthy=metrics.queryMetricRange("HEALTHY",t.instance(),from,to);
            answer=summary(collected,healthy,end);
        } else if (ids.containsKey("UP")) {
            var up=metrics.queryMetricRange("UP",t.instance(),from,to);
            answer=!current(up,end) ? "缺少最新抓取数据，无法判断可达性。"
                    : (last(up)==1 ? "最近一次监控抓取成功。" : "最近一次监控抓取失败。")
                    +"抓取状态仅表示监控可达性，无法据此判断业务是否正常。";
        } else return title+"未配置运行状态指标。";
        if (ticket!=null) focus.confirm(access.actor(),session,ticket,WebFocus.Target.from(match));
        return title+"\n\n"+answer+"\n\n数据来源为 Prometheus，查询最近 "+window.toMinutes()+" 分钟。"
                +(metrics.start().isAfter(op.start()) ? "仅统计当前部署版本生效后的样本。" : "");
    }

    static String summary(PrometheusMetrics.Result collected, PrometheusMetrics.Result healthy, Instant end) {
        if (!current(collected,end) || last(collected)!=1)
            return "最新采集失败或数据不完整，无法判断容器是否健康。";
        if (!current(healthy,end) || timestamp(collected)!=timestamp(healthy))
            return "采集成功，但缺少同一时刻的健康数据，无法判断容器是否健康。";
        long failures=healthy.samples().stream().filter(p -> p.value()==0).count();
        return (last(healthy)==1 ? "最近一次检查显示容器健康。" : "最近一次检查显示容器不健康。")
                +"监控采集成功。窗口内有 "+healthy.samples().size()+" 个健康检查采样点，其中 "+failures+" 个不健康。";
    }

    private static boolean current(PrometheusMetrics.Result data, Instant end) {
        if (!"OK".equals(data.status()) || data.samples().isEmpty()
                || data.samples().stream().anyMatch(p -> p.value()!=0 && p.value()!=1)) return false;
        double age=end.toEpochMilli()/1000.0-timestamp(data);
        // One Prometheus range step, allowing for sub-millisecond timestamp rounding.
        return age>=-0.001 && age<15.001;
    }
    private static double timestamp(PrometheusMetrics.Result data) {
        return data.samples().get(data.samples().size()-1).epochSeconds();
    }
    private static double last(PrometheusMetrics.Result data) {
        return data.samples().get(data.samples().size()-1).value();
    }
}
