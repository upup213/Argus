package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.example.asset.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api/workspace")
@ConditionalOnProperty(name="alerting.enabled",havingValue="true")
public class WorkspaceManagement {
    private final AssetApi access;
    private final JdbcTemplate db;
    private final IncidentService incidents;
    private final ObjectMapper json;
    private final Optional<AlertReportRouter> router;
    public WorkspaceManagement(AssetApi access,JdbcTemplate db,IncidentService incidents,ObjectMapper json,
                               Optional<AlertReportRouter> router) {
        this.access=access;this.db=db;this.incidents=incidents;this.json=json;this.router=router;
    }

    @GetMapping("/models")
    public Map<String,Object> models() {
        access.requireAdmin();
        return router.map(AlertReportRouter::settings).orElse(Map.of("providers",List.of()));
    }

    @PutMapping("/models")
    public void models(@RequestBody WorkspacePolicy.Revision<AlertReportRouter.Choice> update) {
        String actor=access.requireAdmin();
        router.orElseThrow(()->new ResponseStatusException(CONFLICT)).configure(actor,update);
    }

    public record Draft(int version,String action,String reason,String errorCode,String cause,
                        String appliesWhen,String remedy,String verification) {}
    public record Pending(UUID id,UUID event,String author,Draft draft) {}

    private static final String ELIGIBLE = """
            and s.id=s.root_id and s.environment=? and not s.drill and s.service is not null
            """;
    @GetMapping("/events/{event}/knowledge")
    public Map<String,Object> state(@RequestParam String env,@PathVariable UUID event) {
        access.requireWriter(env);
        var rows=db.queryForList("""
                select coalesce(h.version,0) as version,coalesce(h.action,'') as action,
                       h.error_code,h.cause,h.applies_when,h.remedy,h.verification
                """ + WorkspaceApi.FROM + """
                left join lateral (select * from incident_history where root_id=e.id order by version desc limit 1) h on true
                """ + WorkspaceApi.FILTER + ELIGIBLE + " and e.id=?",env,env,env,env,env,env,event);
        if(rows.isEmpty())return Map.of();
        var row=rows.get(0);
        for(var key:List.of("error_code","cause","applies_when","remedy","verification"))
            row.put(key,WorkspaceApi.redact((String)row.get(key)));
        return row;
    }

    private void validate(String env,UUID event,Draft draft) {
        var current=state(env,event);
        if(current.isEmpty() || !Objects.equals(current.get("version"),draft.version()))
            throw new ResponseStatusException(CONFLICT);
        boolean active=Set.of("CONFIRM","CORRECT").contains(current.get("action"));
        if(!(active?Set.of("CORRECT","REVOKE"):Set.of("CONFIRM")).contains(Objects.toString(draft.action(),"")))
            throw new ResponseStatusException(CONFLICT);
        field(draft.reason(),500);
        if(!draft.action().equals("REVOKE")) {
            field(draft.errorCode(),100);field(draft.cause(),500);field(draft.appliesWhen(),500);
            field(draft.remedy(),500);field(draft.verification(),500);
        }
    }
    private static void field(String s,int limit) {
        if(s==null || s.isBlank() || s.length()>limit || s.chars().anyMatch(Character::isISOControl)
                || !s.equals(WorkspaceApi.redact(s))) throw new ResponseStatusException(BAD_REQUEST);
    }

    @PostMapping("/proposals/{event}")
    public UUID propose(@RequestParam String env,@PathVariable UUID event,@RequestBody Draft draft) {
        var author=access.requireWriter(env);
        validate(env,event,draft);
        if("REVOKE".equals(draft.action()))draft=new Draft(draft.version(),"REVOKE",draft.reason(),null,null,null,null,null);
        UUID id=UUID.randomUUID();
        db.update("insert into workspace_proposal(id,environment,event_id,author,body) values(?,?,?,?,?::jsonb)",
                id,env,event,author,json.valueToTree(draft).toString());
        return id;
    }

    @GetMapping("/proposals")
    public List<Pending> pending(@RequestParam String env) {
        access.requireWriter(env);
        return db.query("select * from workspace_proposal where environment=? and decision='PENDING' order by created_at",
                (r,n)->new Pending(r.getObject("id",UUID.class),r.getObject("event_id",UUID.class),
                        r.getString("author"),decode(r.getString("body"))),env);
    }

    private Draft decode(String text) {
        try {return json.readValue(text,Draft.class);}
        catch(java.io.IOException ex){throw new IllegalStateException("Invalid proposal");}
    }

    @Transactional(transactionManager="alertingTransactionManager")
    @PostMapping("/proposals/{id}/review")
    public void review(@RequestParam String env,@PathVariable UUID id,@RequestParam boolean approve) {
        String reviewer=access.requireWriter(env);
        var item=db.query("select * from workspace_proposal where environment=? and id=? and decision='PENDING' for update",
                (r,n)->new Pending(id,r.getObject("event_id",UUID.class),r.getString("author"),decode(r.getString("body"))),
                env,id).stream().findFirst().orElseThrow(()->new ResponseStatusException(CONFLICT));
        if(item.author().equals(reviewer))throw new ResponseStatusException(FORBIDDEN);
        if(approve) {
            var d=item.draft();
            validate(env,item.event(),d);
            try {
                incidents.change(item.event(),new IncidentService.Change(d.version(),d.action(),reviewer,d.reason(),
                        null,d.errorCode(),d.cause(),d.appliesWhen(),d.remedy(),d.verification()));
            } catch(IllegalStateException ex){throw new ResponseStatusException(CONFLICT);}
        }
        db.update("update workspace_proposal set reviewer=?,decision=?,decided_at=now() where id=?",
                reviewer,approve?"APPROVED":"REJECTED",id);
    }
}
