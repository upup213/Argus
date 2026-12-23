package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.asset.DeploymentInvestigation;
import org.example.asset.OperationTask;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;
import java.util.stream.Collectors;

@Component
@ConditionalOnProperty(name={"alerting.enabled","feishu.enabled"},havingValue="true")
@org.springframework.context.annotation.DependsOn("alertingSchemaInitializer")
public class FeishuQueue {
    final String chat;
    private final JdbcTemplate db;
    private final IncidentService incidents;
    private final AlertEventRepository events;
    private final DeploymentInvestigation investigation;
    private final ObjectMapper json;
    private final TransactionTemplate tx;
    private final Set<String> readers, reviewers;
    private final String link;

    FeishuQueue(JdbcTemplate db, IncidentService incidents, AlertEventRepository events,
                DeploymentInvestigation investigation, ObjectMapper json, PlatformTransactionManager manager,
                @Value("${feishu.chat-id:}") String chat, @Value("${feishu.readers:}") String readers,
                @Value("${feishu.reviewers:}") String reviewers, @Value("${feishu.event-base:}") String link) {
        this.db=db;
        this.incidents=incidents;
        this.events=events;
        this.investigation=investigation;
        this.json=json;
        this.chat=chat;
        this.readers=ids(readers);
        this.reviewers=ids(reviewers);
        this.tx=new TransactionTemplate(manager);
        if (!link.isEmpty() && !link.matches("https://[A-Za-z0-9.-]+(:[0-9]+)?(/[A-Za-z0-9._/-]*)?"))
            throw new IllegalArgumentException("Invalid Feishu incident link base");
        this.link=link.replaceFirst("/$","");
    }

    private static Set<String> ids(String csv) {
        return Arrays.stream(csv.split(",")).map(String::strip).filter(x->x.startsWith("ou_")).collect(Collectors.toSet());
    }

    void register() {
        db.update("insert into feishu_channels(chat_id) values(?) on conflict do nothing",chat);
    }

    interface Send { boolean send(String uuid,String body) throws Exception; }

    // Reconcile durable event state outside webhook and analysis transactions.
    void tick(Send send) throws Exception {
        db.update("""
                insert into feishu_outbox(chat_id,event_id,kind,dedup)
                select c.chat_id,e.id,k.kind,e.id::text||':'||k.kind
                from feishu_channels c join alert_events e on e.first_received_at>=c.enabled_at
                cross join lateral (values
                  ('firing',e.status='firing' or e.analysis_status<>'skipped' or exists
                     (select 1 from alert_trace_steps t where t.event_id=e.id and t.stage='webhook' and t.outcome='firing')),
                  ('analysis',e.analysis_status in ('succeeded','dead')
                    or (e.analysis_status='skipped' and e.analysis_error is not null and e.analysis_attempts>0)),
                  ('resolved',e.status='resolved')) k(kind,ready)
                where c.chat_id=? and k.ready and not exists
                  (select 1 from feishu_outbox o where o.chat_id=c.chat_id and o.dedup=e.id::text||':'||k.kind)
                order by e.first_received_at,case k.kind when 'firing' then 1 when 'analysis' then 2 else 3 end
                limit 100 on conflict do nothing
                """,chat);
        var claimed=db.queryForList("""
                update feishu_outbox set attempts=attempts+1,
                  due=now()+interval '1 second' * least(900,30*power(2,least(attempts,5)))
                where id=(select id from feishu_outbox where chat_id=? and sent_at is null and due<=now()
                  order by due,created_at limit 1 for update skip locked)
                returning id,event_id,kind,reply,attempts,created_at<now()-interval '5 minutes' as late
                """,chat);
        if (claimed.isEmpty()) return;
        var item=claimed.get(0);
        UUID id=(UUID)item.get("id");
        UUID event=(UUID)item.get("event_id");
        String body=(String)item.get("reply");
        if (body!=null && ((boolean)item.get("late") || (int)item.get("attempts")>1)) body="[补发 · 历史操作结果] "+body;
        if (body==null) {
            var e=events.findById(event);
            if (e==null) return;
            body=notice(e,item.get("kind").toString(),(boolean)item.get("late") || (int)item.get("attempts")>1);
        }
        if (send.send(id.toString(),body))
            db.update("update feishu_outbox set sent_at=now() where id=?",id);
    }

    String notice(AlertEventRepository.AlertEventView e,String kind,boolean late) throws Exception {
        var labels=json.readTree(e.labelsJson());
        boolean drill=labels.path("drill").asBoolean(false) || json.readTree(e.annotationsJson()).path("drill").asBoolean(false);
        String phase=switch(kind) {
            case "analysis" -> "succeeded".equals(e.analysisStatus())?"分析完成":"分析失败";
            case "resolved" -> "告警恢复";
            default -> "告警触发";
        };
        String instance=labels.path("instance").asText();
        if (!instance.matches("[A-Za-z0-9_.:-]{1,80}")) instance="未知实例";
        String observed=json.readTree(e.annotationsJson()).path("observed").asText();
        String fallback=e.alertName().matches("[a-zA-Z][a-zA-Z0-9_]{0,63}")
                ? (drill?"演练规则 ":"告警规则 ")+e.alertName() : "未提供告警条件";
        String issue=IncidentReview.message(e.alertName(),"issue",fallback);
        String metric=IncidentReview.message(e.alertName(),"metric","");
        if (!metric.isEmpty()) issue+=observed(metric,observed);
        String tip=IncidentReview.tip(e.alertName());
        if ("analysis".equals(kind) && "succeeded".equals(e.analysisStatus())) {
            return (late?"[补发] ":"")+"分析完成 · "+instance+"\n"
                    +IncidentReview.render(e,events.steps(e.id()),drill?"演练，不写入正式记忆":"",json)
                    +evidenceInstructions(e.id());
        }
        boolean done="resolved".equals(e.status());
        var fmt=java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm:ss").withZone(java.time.ZoneId.of("Asia/Shanghai"));
        return "Argus "+(drill?"[演练] ":"")+(late?"[补发] ":"")+phase+" · "+instance
                +"\n"+(done?"已恢复 · ":"critical".equals(e.severity())?"严重告警中 · ":"告警中 · ")+issue
                +"\n北京时间 "+fmt.format(e.startsAt())+(done && e.endsAt()!=null?" 至 "+fmt.format(e.endsAt()):"")
                +("analysis".equals(kind)?"\n告警前 15 分钟的指标与日志\n"+evidence(e.id())+"\n根因尚待核实":"")
                +(done?(drill?"\n本次演练已结束。":"\n建议复核业务成功率和延迟"):"\n建议"+tip)
                +evidenceInstructions(e.id());
    }

    private String evidenceInstructions(UUID eventId) {
        return (link.isEmpty()?"":"\n事件详情 "+link+"/api/incidents/"+eventId)
                +"\n\n查看调查证据（需授权）"
                +"\n命令末尾是告警事件编号，触发、分析和恢复共用同一编号。"
                +"\n在群里 @机器人，粘贴并发送下一行。"
                +"\nargus 证据 "+eventId;
    }

    static String observed(String metric,String raw) {
        if (!raw.matches("[0-9.Ee+-]{1,32}")) return "";
        try {
            double value=Double.parseDouble(raw);
            return Double.isFinite(value)?"（告警记录 "+IncidentEvidence.valueText(metric,value)+"）":"";
        } catch(NumberFormatException ex) { return ""; }
    }

    private String evidence(UUID id) {
        var steps=events.steps(id);
        String snapshot=DatabaseSnapshots.describe(steps,json);
        String summary=steps.stream().map(IncidentEvidence::summary).map(IncidentEvidence::readable)
                .filter(line -> !line.isEmpty()).limit(6).collect(Collectors.joining("\n"));
        return (summary.isEmpty()?"暂无工具摘要":summary)
                +(snapshot.isEmpty()?"":"\n数据库现场快照（北京时间）\n"+snapshot);
    }

    void handle(String group,String actor,String mid,String text) {
        if (actor==null || mid==null || mid.isBlank()) return;
        String[] args=text.split("\\s+",5);
        String op=args.length>1?args[1]:"";
        boolean write=Set.of("确认","纠正","撤销").contains(op);
        boolean read=Set.of("证据","排查","复盘").contains(op);
        UUID event=parseId(args);
        boolean allowed=chat.equals(group) && (reviewers.contains(actor) || read && readers.contains(actor));
        String command=read || write?op:"unknown";
        try {
            tx.executeWithoutResult(status -> {
                if (!audit(mid,actor,event,command,allowed?"accepted":"denied") || !allowed) return;
                if (event==null || !(read || write)) throw new IllegalArgumentException();
                String reply;
                if ("排查".equals(op)) {
                    reply=inspect(event,op,actor);
                } else {
                    var task = new OperationTask(DeploymentInvestigation.Source.FEISHU, actor,
                            org.example.common.RequestEvidence.capture() == null ? mid : OperationTask.correlationId(), chat, event,
                            write ? OperationTask.Intent.REVIEW_EDIT : OperationTask.Intent.REVIEW,
                            null, null, null, null, null);
                    if (write) {
                        task.require(OperationTask.Scope.REVIEW_WRITE);
                        reply=review(task.eventId(),task.actor(),args);
                    } else {
                        task.require(OperationTask.Scope.EVENT_READ);
                        reply=inspect(task.eventId(),op,task.actor());
                    }
                }
                reply(mid,event,reply);
            });
        } catch (IllegalArgumentException | IllegalStateException | NoSuchElementException ex) {
            tx.executeWithoutResult(status -> {
                if (audit(mid,actor,event,command,"rejected") && allowed)
                    reply(mid,null,"Argus 请求未执行，请检查事件、版本、复盘状态和参数。");
            });
        }
    }

    private static UUID parseId(String[] args) {
        try { return args.length>=3 ? UUID.fromString(args[2]) : null; }
        catch (IllegalArgumentException ex) { return null; }
    }

    private boolean audit(String mid,String actor,UUID id,String op,String outcome) {
        return db.update("""
                insert into feishu_actions(message_id,actor,event_id,command,outcome)
                values(?,?,?,?,?) on conflict do nothing
                """,mid,actor,id,op,outcome)==1;
    }

    private void reply(String mid,UUID event,String body) {
        db.update("""
                insert into feishu_outbox(chat_id,event_id,kind,dedup,reply) values(?,?,'reply',?,?)
                """,chat,event,"reply:"+mid,body);
    }

    private String inspect(UUID id,String op,String actor) {
        if ("排查".equals(op)) {
            try {
                var result=investigation.inspectFeishu(actor,chat,id);
                return "告警事件编号 "+result.eventId()+"\n"+result.answer();
            } catch (ResponseStatusException | DeploymentInvestigation.Clarification ex) {
                // The channel audit records the rejection without exposing event or scope details.
                throw new IllegalArgumentException();
            }
        }
        var e=events.findById(id);
        if (e==null) throw new NoSuchElementException();
        var detail=incidents.detail(id);
        String header="告警事件编号 "+id+"\n复盘主事件编号 "+detail.get("incidentId")+" · 版本 "+detail.get("version");
        if ("复盘".equals(op)) return detail.get("reviewDraft")+"\n"+header;
        return header
                +"\n"+("succeeded".equals(e.analysisStatus())?"分析完成":"分析尚未成功")+"\n告警前 15 分钟的指标与日志\n"+evidence(id);
    }

    private String review(UUID id,String actor,String[] args) {
        if (args.length!=5) throw new IllegalArgumentException();
        String action=switch(args[1]) {
            case "确认" -> "CONFIRM";
            case "纠正" -> "CORRECT";
            default -> "REVOKE";
        };
        String[] f=args[4].split("\\|",-1);
        boolean revoke=action.equals("REVOKE");
        if (f.length!=(revoke?1:6)) throw new IllegalArgumentException();
        int version=incidents.change(id,new IncidentService.Change(Integer.valueOf(args[3]),action,actor,f[0],null,
                revoke?null:f[1],revoke?null:f[2],revoke?null:f[3],revoke?null:f[4],revoke?null:f[5]));
        return "已"+args[1]+"，复盘版本 "+version+"\n复盘主事件编号 "+id;
    }
}
