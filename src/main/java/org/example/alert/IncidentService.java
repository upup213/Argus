package org.example.alert;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@ConditionalOnProperty(prefix="alerting", name="enabled", havingValue="true")
public class IncidentService {
    private final JdbcTemplate db;
    private final AlertEventRepository events;

    private final com.fasterxml.jackson.databind.ObjectMapper mapper;

    public IncidentService(JdbcTemplate db, AlertEventRepository events, com.fasterxml.jackson.databind.ObjectMapper mapper) {
        this.mapper = mapper;
        this.db = db;
        this.events = events;
    }

    public record Change(Integer version, String action, String actor, String reason, UUID memberId,
                         String errorCode, String cause, String appliesWhen, String remedy, String verification) {}
    public record Case(UUID id, int version, String errorCode, String cause, String appliesWhen,
                       String remedy, String verification) {}
    private record Scope(UUID root, String service, String environment, boolean drill) {}

    private Scope scope(UUID id) {
        return db.query("select * from incident_scope where id=?", (rs,n) ->
                new Scope(rs.getObject("root_id",UUID.class),rs.getString("service"),
                        rs.getString("environment"),rs.getBoolean("drill")),id)
                .stream().findFirst().orElseThrow(NoSuchElementException::new);
    }

    private int version(UUID id) {
        return db.queryForObject("select coalesce(max(version),0) from incident_history where root_id=?",Integer.class,id);
    }

    /** Returns only the chosen event's stored review, with no live collection or linked-event export. */
    public String webReview(UUID id, org.example.asset.AssetApi.ChatAccess access) {
        var event = events.findById(id);
        if (event == null) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN);
        com.fasterxml.jackson.databind.JsonNode labels;
        try { labels = mapper.readTree(event.labelsJson()); }
        catch (com.fasterxml.jackson.core.JsonProcessingException ex) { throw new IllegalStateException("Invalid stored alert labels", ex); }
        String environment = labels.path("environment").asText("");
        String scrapeEnvironment = labels.path("argus_env").asText("");
        if (environment.isEmpty()) environment = scrapeEnvironment;
        if (!scrapeEnvironment.isEmpty() && !environment.equals(scrapeEnvironment))
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN);
        access.requireEnvironmentRead(environment);
        return "事件 " + id + "\n" + IncidentReview.render(event, events.steps(id), "历史记录，未读取现场", mapper);
    }

    @Transactional(readOnly=true, isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public Map<String,Object> detail(UUID event) {
        Scope current = scope(event);
        UUID root = current.root();
        var members = db.queryForList("select id from incident_scope where root_id=? order by starts_at,id", UUID.class,root);
        var history = db.queryForList("select * from incident_history where root_id=? order by version",root);
        var suggestions = db.queryForList("""
                select b.id from incident_scope a join incident_scope b
                on a.environment=b.environment and a.service=b.service and a.drill=b.drill
                and b.id=b.root_id and a.id<>b.id
                join alert_events x on x.id=a.id join alert_events y on y.id=b.id
                and (a.alert_name=b.alert_name or (nullif(x.labels->>'symptom','')=y.labels->>'symptom'
                    and nullif(x.labels->>'instance','')=y.labels->>'instance'))
                and b.starts_at between a.starts_at-interval '15 minutes' and a.starts_at+interval '15 minutes'
                where a.id=? and not exists (select 1 from incident_history h where h.root_id=b.id)
                order by abs(extract(epoch from b.starts_at-a.starts_at)), b.id limit 5
                """,UUID.class,root);
        var timeline = db.queryForList("""
                with members as (select id from incident_scope where root_id=?)
                select id as event_id, starts_at as at, 'alert' as kind, 0::bigint as reference
                from alert_events join members using(id)
                union all select id, ends_at, 'resolved', 0 from alert_events join members using(id)
                where status='resolved' and ends_at is not null
                union all select event_id,recorded_at,stage,sequence_id from alert_trace_steps
                join members on members.id=event_id
                union all select root_id,recorded_at,action,version from incident_history where root_id=?
                order by at,event_id,reference
                """,root,root);
        String last = history.isEmpty() ? "" : String.valueOf(history.get(history.size()-1).get("action"));
        String state = current.drill() ? "演练，禁止写入正式记忆"
                : current.environment()==null || current.service()==null ? "缺少服务或环境，无法入库"
                : switch (last) {
                    case "CONFIRM", "CORRECT" -> "已人工确认";
                    case "REVOKE" -> "已撤销";
                    default -> "待人工确认";
                };
        var data = new ArrayList<Map<String,Object>>();
        String draft = "";
        for (UUID id : members) {
            var view = events.findById(id);
            var steps = events.steps(id);
            var facts = IncidentEvidence.chain(steps,mapper);
            data.add(Map.of("event",view,"steps",steps,"evidenceChain",facts));
            if (id.equals(event)) draft = IncidentReview.render(view,steps,state,mapper);
        }
        var progress=db.queryForMap("""
                select count(*) as total, count(*) filter(where analysis_status='succeeded') as completed,
                       count(*) filter(where status='resolved') as resolved
                from alert_events join incident_scope using(id) where root_id=?
                """,root);
        return Map.of("progress",progress,"incidentId",root,"timeline",timeline,"version",history.size(),"history",history,
                "suggestions",suggestions,"events",data,"reviewDraft",draft);
    }

    private static String field(String s,int limit) {
        if (s==null || s.isBlank() || s.length()>limit || s.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException();
        return s.strip();
    }

    @Transactional
    public int change(UUID root, Change c) {
        String actor=field(c.actor(),80), reason=field(c.reason(),500), action=field(c.action(),16);
        UUID member=c.memberId();
        boolean grouping=Set.of("MERGE","SPLIT").contains(action);
        if (grouping!=(member!=null) || root.equals(member) || c.version()==null) throw new IllegalArgumentException();
        // Lock in one order so two operators cannot create a cycle or lose a revision.
        db.queryForList("select id from alert_events where id in (?,?) order by id for update",root,member);
        Scope s=scope(root);
        int current=version(root);
        if (!root.equals(s.root()) || current!=c.version()) throw new IllegalStateException();
        String last=db.query("select action from incident_history where root_id=? and version=?",
                (rs,n)->rs.getString(1),root,current).stream().findFirst().orElse("");
        boolean active=last.equals("CONFIRM") || last.equals("CORRECT");
        if (grouping) {
            Scope other=scope(member);
            if (active || Boolean.TRUE.equals(db.queryForObject("""
                    SELECT EXISTS(SELECT FROM alert_events e JOIN incident_scope s ON s.id=e.id
                        WHERE s.root_id IN (?,?) AND e.analysis_status='running')
                    """,Boolean.class,root,member))) throw new IllegalStateException();
            if ("MERGE".equals(action)) {
                if (!other.root().equals(member) || s.drill()!=other.drill()
                        || s.service()==null || !s.service().equals(other.service())
                        || s.environment()==null || !s.environment().equals(other.environment()) || version(member)!=0)
                    throw new IllegalStateException();
                db.update("insert into incident_members(event_id,root_id) values(?,?)",member,root);
            } else if (db.update("delete from incident_members where event_id=? and root_id=?",member,root)!=1) {
                throw new IllegalStateException();
            }
        } else {
            if (!Set.of("CONFIRM","CORRECT","REVOKE").contains(action)) throw new IllegalArgumentException();
            if (action.equals("CONFIRM") ? active : !active) throw new IllegalStateException();
            if (!action.equals("REVOKE") && (s.drill() || s.environment()==null || s.service()==null))
                throw new IllegalStateException();
        }
        boolean save=action.equals("CONFIRM") || action.equals("CORRECT");
        db.update("""
                insert into incident_history(root_id,version,actor,reason,action,member_id,error_code,cause,applies_when,remedy,verification)
                values(?,?,?,?,?,?,?,?,?,?,?)
                """,root,current+1,actor,reason,action,member,save?field(c.errorCode(),100):null,
                save?field(c.cause(),500):null,save?field(c.appliesWhen(),500):null,
                save?field(c.remedy(),500):null,save?field(c.verification(),500):null);
        return current+1;
    }

    public List<Case> recall(UUID event, Set<String> codes) {
        return recall(event, codes, false);
    }

    /** Only approved prior cases for the same authorized service, version and symptom. */
    public List<Case> webExperience(UUID event,String environment,org.example.asset.AssetApi.ChatAccess access) {
        access.investigationEnvironment(environment);
        var scope=scope(event);
        if (scope==null || scope.drill() || !environment.equals(scope.environment())) return List.of();
        return recallForInvestigation(event,Set.of());
    }

    IncidentRecallTool investigationRecall(UUID event, java.util.function.Supplier<Set<String>> observed) {
        return new IncidentRecallTool(this, event, observed);
    }

    List<Case> recallForInvestigation(UUID event, Set<String> observed) {
        return recall(event, observed, true);
    }

    private List<Case> recall(UUID event, Set<String> codes, boolean investigation) {
        // Only server-observed exceptions may broaden the match beyond the original alert name.
        return db.query("""
                select b.id,h.* from incident_scope a join incident_scope b
                on a.environment=b.environment and a.service=b.service
                and not a.drill and not b.drill and b.id=b.root_id and b.id<>a.root_id and b.starts_at<a.starts_at
                join alert_events current_event on current_event.id=a.id
                join alert_events past on past.id=b.id
                join lateral (select * from incident_history where root_id=b.id order by version desc limit 1) h on true
                where a.id=? and h.action in ('CONFIRM','CORRECT')
                and (not ? or (
                    nullif(trim(current_event.labels->>'version'),'') is not distinct from nullif(trim(past.labels->>'version'),'')
                    and nullif(trim(current_event.labels->>'symptom'),'') is not distinct from nullif(trim(past.labels->>'symptom'),'')
                    and coalesce(nullif(trim(current_event.labels->>'argus_env'),''),a.environment)=a.environment
                    and coalesce(nullif(trim(past.labels->>'argus_env'),''),b.environment)=b.environment))
                and (a.alert_name=b.alert_name or (? and nullif(trim(current_event.labels->>'symptom'),'') is not null
                    and nullif(trim(current_event.labels->>'version'),'') is not null and h.error_code=any(?)))
                order by (h.error_code=any(?)) desc,h.recorded_at desc,b.id limit 3
                """,(r,n)->new Case(r.getObject("id",UUID.class),r.getInt("version"),r.getString("error_code"),
                r.getString("cause"),r.getString("applies_when"),r.getString("remedy"),r.getString("verification")),
                event,investigation,investigation,codes.toArray(String[]::new),codes.toArray(String[]::new));
    }

    static String appendix(List<Case> cases, Set<String> codes) {
        if (cases.isEmpty()) return "";
        StringBuilder result=new StringBuilder("\n\n## 已确认的历史案例（不作为本次证据）\n");
        for (Case item:cases) {
            String status=codes.isEmpty()?"本次缺少异常类型，适用性待验证":
                    codes.contains(item.errorCode())?"异常类型相同，根因待验证":"异常类型冲突，以本次证据为准，历史根因待验证";
            result.append("\n- %s v%d · %s · %s\n".formatted(item.id(),item.version(),item.errorCode(),status));
            if (codes.contains(item.errorCode()))
                result.append("  历史根因 %s。适用条件 %s。历史处置 %s。验证 %s。\n"
                        .formatted(item.cause(),item.appliesWhen(),item.remedy(),item.verification()));
        }
        return result.toString();
    }
}
