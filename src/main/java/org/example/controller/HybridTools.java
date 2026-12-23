package org.example.controller;

import org.example.asset.*;
import org.example.asset.AssetApi.ChatAccess;
import org.example.controller.InvestigationScope.Target;
import org.example.common.RequestEvidence;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import static org.springframework.http.HttpStatus.FORBIDDEN;

/** Each handle is issued by the server. The model never supplies an environment, query or actor. */
@Service
@ConditionalOnProperty(name="alerting.enabled",havingValue="true")
class HybridTools {
    enum Tool {
        INVENTORY("列出已登记服务和主机"), ASSET("查指定部署的位置和观测绑定，可一次选最多三个部署"),
        TOPOLOGY("查服务依赖谁、被谁依赖"), MANUAL("查当前环境的生效手册"),
        STATUS("检查部署健康，可一次选最多三个部署"), ALERTS("列出指定部署的窗口内告警"),
        EXPERIENCE("查窗口内告警对应的已审核历史经验，仅作参考，不能证明本次根因"),
        RCA("委托 Supervisor 调查单个目标的指标和日志，仅用于实际查因或有异常需深入调查"),
        FINAL("根据已有证据回答");
        final String description;
        Tool(String description) { this.description=description; }
    }

    static EnumSet<Tool> allowed(WebIntentClassifier.Kind kind) {
        var set=EnumSet.of(Tool.FINAL);
        switch (kind) {
            case EXPLORE, ASSET -> set.addAll(List.of(Tool.INVENTORY,Tool.ASSET,Tool.TOPOLOGY,Tool.MANUAL));
            case COMPOSITE -> set=EnumSet.allOf(Tool.class);
            case STATUS -> set.addAll(List.of(Tool.TOPOLOGY,Tool.STATUS,Tool.ASSET,Tool.ALERTS));
            case RCA -> set.addAll(List.of(Tool.TOPOLOGY,Tool.ASSET,Tool.ALERTS,Tool.MANUAL,Tool.EXPERIENCE));
            default -> { }
        }
        return set;
    }

    record Context(ChatAccess access,String session,WebFocus.Snapshot focus,ManualSearchTool manuals) {}
    record Item(Target target,String name,String host,Set<String> aliases) {
        boolean matches(String text) {
            if (text==null) return false;
            return target.id().equals(text) || target.service().equals(text) || name.equalsIgnoreCase(text)
                    || aliases.stream().anyMatch(text::equalsIgnoreCase);
        }
    }
    private final Assets assets;
    private final AssetApi api;
    private final InvestigationScope scope;
    private final WebStatus status;
    private final org.example.alert.IncidentService incidents;
    private final ExecutorService pool=new ThreadPoolExecutor(3,6,30,TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(24),r -> new Thread(r,"web-health"));

    HybridTools(Assets assets,AssetApi api,InvestigationScope scope,WebStatus status,org.example.alert.IncidentService incidents) {
        this.assets=assets;
        this.api=api;
        this.scope=scope;
        this.status=status;
        this.incidents=incidents;
    }
    @jakarta.annotation.PreDestroy void close() { pool.shutdownNow(); }

    List<Item> catalog(Context ctx,HybridState s) {
        ctx.access.requireEnvironmentRead(s.env);
        var rows=assets.list(s.env,null);
        var items=new ArrayList<Item>();
        for (var v:rows.values()) {
            var d=v.asset();
            if (!d.active() || d.kind()!=Assets.Kind.DEPLOYMENT || d.host()==null || d.service()==null) continue;
            var host=rows.get(d.host());
            var service=rows.get(d.service());
            if (host==null || service==null || !host.asset().active() || !service.asset().active()
                    || service.asset().kind()!=Assets.Kind.SERVICE || host.asset().kind()!=Assets.Kind.HOST) continue;
            var p=d.prometheus();
            var target=new Target(d.service(),d.id(),v.revision(),service.revision(),host.revision(),
                    p==null?null:p.job(),p==null?null:p.instance());
            items.add(new Item(target,service.asset().name(),host.asset().name(),
                    service.asset().aliases()==null?Set.of():service.asset().aliases()));
        }
        items.sort(Comparator.comparing(x->x.target.id()));
        if (!items.stream().map(Item::target).toList().containsAll(s.bindings))
            throw new ResponseStatusException(FORBIDDEN);
        return items;
    }

    String read(Context ctx, HybridState s,Tool tool,Item selected,List<Item> items) {
        s.check();
        var access=ctx.access;
        access.requireEnvironmentRead(s.env);
        var id=selected==null ? null : selected.target.id();
        var service=selected==null ? null : selected.target.service();
        if (tool==Tool.MANUAL) {
            if (ctx.manuals==null) return "未授权手册查询。";
            var r=ctx.manuals.consult(s.env,s.goal);
            return r.hits().isEmpty() ? "没有匹配的手册内容。" : String.join("\n",r.hits().stream()
                    .map(h -> h.title()+" 版本 "+h.version()+" "+h.id()+" "+h.content()).toList());
        }
        if (tool==Tool.ALERTS || tool==Tool.EXPERIENCE) {
            var now=Instant.now();
            var events=scope.read(access,s.env,now.minusSeconds(60L*s.minutes()),now,true);
            var matching=events.groups().stream().flatMap(g -> g.members().stream())
                    .filter(e -> e.target().equals(selected.target)).limit(10).toList();
            if (tool==Tool.EXPERIENCE) {
                var cases=matching.stream().limit(3)
                        .flatMap(e->incidents.webExperience(e.id(),s.env,access).stream()).distinct().limit(3)
                        .map(h->"历史案例 "+h.id()+"，适用条件 "+h.appliesWhen()+"，历史原因 "+h.cause()
                                +"，处理 "+h.remedy()+"，验证 "+h.verification()).toList();
                return cases.isEmpty()?"没有匹配的已审核历史经验。":String.join("\n",cases);
            }
            var names=matching.stream()
                    .map(e -> e.name()+" "+e.id()+" 开始于 "+e.at()).toList();
            return names.isEmpty() ? "窗口内未找到关联的非演练告警，不能据此确定服务健康。" : String.join("\n",names);
        }
        OperationTask.web(access.actor(),ctx.session,OperationTask.Intent.ASSET,s.env,service,id,null)
                .require(OperationTask.Scope.ASSET_READ);
        if (tool==Tool.INVENTORY)
            return items.isEmpty() ? "未找到有效部署。" : "当前显示 "+Math.min(40,items.size())+" 个部署"
                    +(items.size()>40?"（已截断）":"")+"\n"+String.join("\n",items.stream().limit(40)
                    .map(i->i.name+" / "+i.target.id()+" 部署在 "+i.host).toList());
        var match=access.pinned(s.env,service,id,false);
        if (match==null) throw new ResponseStatusException(FORBIDDEN);
        if (tool==Tool.ASSET) return api.formatDeployment(new Assets.Result("OK",List.of(),List.of(match)));
        if (tool!=Tool.TOPOLOGY) throw new IllegalArgumentException();
        var rows=assets.list(s.env,null);
        var edges=new LinkedHashSet<String>();
        for (var v:rows.values()) {
            var edge=v.asset();
            if (edge.kind()!=Assets.Kind.DEPENDENCY || !edge.active()) continue;
            boolean out=service.equals(edge.service());
            if (!out && !service.equals(edge.targetService())) continue;
            var peer=out ? edge.targetService() : edge.service();
            var row=rows.get(peer);
            if (row==null || !row.asset().active() || row.asset().kind()!=Assets.Kind.SERVICE) continue;
            var targets=items.stream().filter(i -> i.target.service().equals(peer)).map(i->i.target.id()).toList();
            var label=row.asset().name()+"（"+(targets.isEmpty()?"无有效部署":String.join("、",targets))+"）";
            edges.add(out ? selected.name+" 依赖 "+label : label+" 依赖 "+selected.name);
            s.discovered.addAll(targets);
            if (out) s.downstream.addAll(targets);
        }
        return edges.isEmpty()?"未登记直接依赖关系。":"直接依赖关系共 "+edges.size()+" 条\n"+String.join("\n",edges);
    }

    List<String> health(Context ctx,HybridState s,List<Item> items) {
        var now=Instant.now();
        var task=new WebInvestigation.Task(s.id,s.env,s.goal,now.minusSeconds(60L*s.minutes()),now,
                now.plusSeconds(900),s.remaining(),0,null,List.of(),List.of());
        var trace=RequestEvidence.capture();
        var jobs=new ArrayList<Future<String>>();
        try {
            for (var item:items) jobs.add(pool.submit(() -> RequestEvidence.invoke(trace,()-> {
                s.check();
                ctx.access.investigationEnvironment(s.env);
                return status.check(ctx.access,ctx.session,task,item.target,null,false);
            })));
            var result=new ArrayList<String>();
            for (var job:jobs) result.add(job.get(s.remaining(),TimeUnit.MILLISECONDS));
            return result;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new HybridState.Limit();
        } catch (TimeoutException ex) {
            throw new HybridState.Limit();
        } catch (ExecutionException ex) {
            if (ex.getCause() instanceof RuntimeException err) throw err;
            throw new IllegalStateException(ex);
        } finally { jobs.forEach(j -> j.cancel(true)); }
    }
}
