package org.example.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.asset.AssetApi.ChatAccess;
import org.example.common.RequestEvidence;
import org.example.controller.InvestigationScope.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

@Service
@ConditionalOnProperty(name="alerting.enabled", havingValue="true")
public class WebInvestigation {
    public record Reply(UUID taskId, UUID questionId, int revision, String environment, String action, String value) {}
    public record Option(String id,String label) {}
    public enum Field { DEPLOYMENT, INCIDENT, STATUS_DEPLOYMENT }
    public record Ask(UUID taskId, UUID questionId, int revision, String environment, Instant expiresAt,
                      Field field, String question, String reason, List<String> sources,
                      String blockedStep, List<Option> options) {}
    public record Result(String text, Ask ask, UUID taskId, @com.fasterxml.jackson.annotation.JsonIgnore HybridState continuation) {
        Result(String text,Ask ask,UUID taskId) { this(text,ask,taskId,null); }
    }
    record Task(UUID id, String env, String goal, Instant start, Instant end, Instant expires,
                int budgetMillis, int revision, Field field, List<Target> targets, List<Group> groups, HybridState continuation) {
        Task(UUID id,String env,String goal,Instant start,Instant end,Instant expires,int budgetMillis,
             int revision,Field field,List<Target> targets,List<Group> groups) {
            this(id,env,goal,start,end,expires,budgetMillis,revision,field,targets,groups,null);
        }
        Task pause(Field missing, List<Target> candidates, List<Group> incidents) {
            return new Task(id,env,goal,start,end,expires,budgetMillis,revision+1,missing,candidates,incidents,continuation);
        }
    }

    private final InvestigationScope scope;
    private final WebEvidence evidence;
    private final WebStatus status;
    private final JdbcTemplate db;
    private final ObjectMapper mapper;
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(WebInvestigation.class);
    private static final String INVALID="问题已失效、已处理或不属于当前会话，未执行调查。";
    private static final String DENIED="没有当前环境的现场调查权限，未执行调查。";

    WebInvestigation(InvestigationScope scope, WebEvidence evidence, JdbcTemplate db, ObjectMapper mapper, WebStatus status) {
        this.scope=scope;
        this.evidence=evidence;
        this.status=status;
        this.db=db;
        this.mapper=mapper;
    }

    Result run(ChatAccess access, String session, String question, WebIntentClassifier.Choice intent,
               WebFocus.Target prior, Reply reply, WebFocus.Snapshot focus) {
        return run(access,session,question,intent,prior,reply,focus,null);
    }

    Result run(ChatAccess access,String session,String question,WebIntentClassifier.Choice intent,
               WebFocus.Target prior,Reply reply,WebFocus.Snapshot focus,HybridState state) {
        boolean health=intent!=null && intent.kind()==WebIntentClassifier.Kind.STATUS;
        RequestEvidence.route(reply!=null ? "WEB_REPLY" : health ? "WEB_STATUS" : "WEB_RCA");
        try {
            if (access==null) throw new ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN);
            if (reply!=null) return resume(access,session,reply,focus);
            String env=access.investigationEnvironment(prior==null ? intent.environment() : prior.environment());
            Instant now=Instant.now();
            int minutes=intent.minutes()==null ? 15 : intent.minutes();
            Task task=new Task(state==null ? UUID.randomUUID() : state.id,env,question,now.minusSeconds(60L*minutes),now,
                    now.plusSeconds(900),state==null ? 60000 : state.remaining(),0,null,List.of(),List.of(),state);
            var snapshot=scope.read(access,env,task.start,now,!health);
            List<Target> candidates=scope.named(access,env,intent.service(),snapshot.targets());
            if (prior!=null) candidates=candidates.stream().filter(t -> t.id().equals(prior.deploymentId())
                    && t.service().equals(prior.serviceId())).toList();
            if (intent.deployment()!=null) candidates=candidates.stream()
                    .filter(t -> t.id().equals(intent.deployment())).toList();
            if (candidates.isEmpty() && (prior!=null || intent.deployment()!=null))
                return finish(task,"当前范围没有有效的指定部署，未扩大调查范围。");
            if (health) {
                if (candidates.isEmpty()) return finish(task,"当前环境找不到匹配的有效部署，请核对服务名或部署 ID。");
                if (candidates.size()!=1 || intent.target()==WebIntentClassifier.Target.NONE && intent.deployment()==null)
                    return pause(access,session,task.pause(Field.STATUS_DEPLOYMENT,candidates,List.of()));
                return observed(task,status.check(access,session,task,candidates.get(0),focus,prior!=null));
            }
            if (intent.eventId()!=null) {
                var known=candidates;
                var match=snapshot.groups().stream().filter(g -> g.members().stream().anyMatch(e ->
                        e.id().toString().equalsIgnoreCase(intent.eventId()) && known.contains(e.target()))).findFirst();
                if (match.isEmpty()) return finish(task,"当前授权范围和时间窗内未找到该事件的有效部署。");
                return investigate(access,session,task,match.get(),null);
            }
            return resolve(access,session,task,candidates,snapshot.groups());
        } catch (ResponseStatusException ex) {
            RequestEvidence.route("DENIED");
            return new Result(DENIED,null,null);
        } catch (Exception ex) {
            LOG.warn("web investigation unavailable error={}",ex.getClass().getSimpleName());
            return new Result("调查未完成。暂时无法核实授权范围、任务或证据。",null,null);
        }
    }

    private Result resolve(ChatAccess access,String session,Task task,List<Target> candidates,
                           List<Group> all) throws Exception {
        var groups=all.stream().filter(g -> g.members().stream().anyMatch(e -> candidates.contains(e.target()))).toList();
        if (groups.size()==1) return investigate(access,session,task,groups.get(0),null);
        if (groups.size()>1)
            return pause(access,session,task.pause(Field.INCIDENT,candidates,groups));
        if (candidates.size()==1) return investigate(access,session,task,null,candidates.get(0));
        if (task.field!=null) return finish(task,"尚无法唯一定位部署，未扩大调查范围。");
        return pause(access,session,task.pause(Field.DEPLOYMENT,candidates,groups));
    }

    // Server-owned fields and text. Neither model output nor user messages can supply a question.
    static Ask card(Task task, UUID questionId) {
        boolean incident=task.field==Field.INCIDENT;
        List<Option> options=incident ? task.groups.stream().limit(12).map(g -> {
            var e=g.first();
            return new Option(e.id().toString(),e.name()+" · "+e.target().id()+" · "+e.at()
                    +" · "+e.id().toString().substring(0,8)+(g.members().size()>1 ? " 等 "+g.members().size()+" 条" : ""));
        }).toList() : task.targets.stream().limit(12).map(t -> new Option(t.id(),t.service()+" / "+t.id())).toList();
        if (task.field==Field.STATUS_DEPLOYMENT)
            return new Ask(task.id,questionId,task.revision,task.env,task.expires,Field.DEPLOYMENT,
                    "要检查哪个部署的运行状态？","还不能唯一确定本次要检查的部署。",
                    List.of("会话","授权部署"),"确定状态查询目标",options);
        return new Ask(task.id,questionId,task.revision,task.env,task.expires,task.field,
                incident ? "这次想调查哪起事件？" : "这次想调查哪个服务或部署？",
                incident ? "时间窗内有多起事件，现有证据无法唯一定位你的目标。"
                        : "会话和近期告警无法唯一定位要调查的部署。",
                List.of("会话","授权部署","近期告警","依赖拓扑"),"限定现场取证范围",options);
    }

    private Result pause(ChatAccess access,String session,Task task) throws Exception {
        access.investigationEnvironment(task.env);
        if (task.continuation!=null) {
            if (task.continuation.pauses++>=2) return finish(task,"仍无法确定调查目标，已停止追问。");
            task.continuation.suspend();
        }
        Ask ask=card(task,UUID.randomUUID());
        db.update("""
                insert into web_investigation_wait(question_id,task_id,revision,actor,session_id,environment,expires_at,state)
                values(?,?,?,?,?,?,?,?::jsonb)
                """,ask.questionId(),task.id,task.revision,access.actor(),session,task.env,
                Timestamp.from(task.expires),mapper.writeValueAsString(task));
        RequestEvidence.route("WEB_ASK");
        return new Result(task.field==Field.STATUS_DEPLOYMENT ? "已核对 "+task.env+" 的授权资产，请选择要检查的部署。"
                : "已核对 "+task.env+" 的授权资产和告警。调查已暂停，等待选择目标。",ask,task.id);
    }

    private Result resume(ChatAccess access,String session,Reply r,WebFocus.Snapshot focus) throws Exception {
        if (r.taskId==null || r.questionId==null || r.environment==null || r.action==null
                || !Set.of("select","supplement","unsure","cancel").contains(r.action)
                || r.value!=null && r.value.length()>128) return new Result(INVALID,null,null);
        String env=access.investigationEnvironment(r.environment);
        Object[] args={r.questionId,r.taskId,r.revision,access.actor(),session,env};
        String where=" where question_id=? and task_id=? and revision=? and actor=? and session_id=?"
                +" and environment=? and expires_at>clock_timestamp()";
        var rows=db.queryForList("select state::text from web_investigation_wait"+where,String.class,args);
        if (rows.isEmpty()) return new Result(INVALID,null,null);
        var task=mapper.readValue(rows.get(0),Task.class);
        String value=r.value==null ? "" : r.value.strip();
        if (r.action.equals("select") && card(task,r.questionId).options.stream().noneMatch(o -> o.id.equals(value)))
            return new Result(INVALID,null,null);
        if (r.action.equals("supplement") && value.isEmpty()) return new Result(INVALID,null,null);
        // Single-use across instances. Never hold a database transaction while running the model.
        if (db.update("delete from web_investigation_wait"+where,args)!=1) return new Result(INVALID,null,null);
        if (r.action.equals("cancel")) return finish(task,"调查已取消。");
        if (task.continuation!=null) {
            task.continuation.restart();
            if (!task.continuation.env.equals(env) || !task.id.equals(task.continuation.id))
                return new Result(INVALID,null,null);
        }
        boolean health=task.field==Field.STATUS_DEPLOYMENT;
        var current=scope.read(access,env,task.start,task.end,!health);
        if (task.continuation!=null && !current.targets().containsAll(task.continuation.bindings))
            return finish(task,"此前取证的部署已变化，请重新发起调查。");
        if (r.action.equals("unsure")) {
            if (health) return finish(task,"没有明确要检查的部署，未查询现场。");
            if (task.targets.size()==1 && current.targets().contains(task.targets.get(0)))
                return investigate(access,session,task,null,task.targets.get(0));
            return finish(task,"缺少明确的调查目标，未猜测事件或扩大范围。");
        }
        if (task.field==Field.INCIDENT) {
            var group=task.groups.stream().filter(g -> g.contains(value)).findFirst();
            if (group.isEmpty() || !current.groups().contains(group.get()))
                return finish(task,"事件或部署已变化，未执行调查。");
            return investigate(access,session,task,group.get(),null);
        }
        var allowed=task.targets.isEmpty() ? current.targets() : task.targets.stream().filter(current.targets()::contains).toList();
        var selected=scope.named(access,env,value,allowed);
        if (selected.size()!=1) return finish(task,"补充信息未匹配唯一有效部署，未执行调查。");
        if (health) {
            RequestEvidence.route("WEB_STATUS");
            if (task.continuation!=null) {
                task.continuation.pendingTarget=selected.get(0).id();
                task.continuation.discovered.add(selected.get(0).id());
            }
            return observed(task,status.check(access,session,task,selected.get(0),focus,false));
        }
        return resolve(access,session,task,selected,current.groups());
    }

    private Result investigate(ChatAccess access,String session,Task task,Group group,Target target) {
        RequestEvidence.route("WEB_RCA");
        return observed(task,evidence.collect(access,session,task,group,target));
    }

    private static Result observed(Task task,String text) { return new Result(text,null,task.id,task.continuation); }

    private static Result finish(Task task,String text) { return new Result(text,null,task.id); }

    void clear(String actor,String session) {
        db.update("delete from web_investigation_wait where actor=? and session_id=?",actor,session);
    }

    @Scheduled(fixedDelay=60000)
    void expire() { db.update("delete from web_investigation_wait where expires_at<=clock_timestamp()"); }
}
