package org.example.alert;

import java.util.*;
import org.example.asset.AssetApi;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@RestController
@RequestMapping("/api/workspace")
@ConditionalOnProperty(name="alerting.enabled", havingValue="true")
public class WorkspaceApi {
    private final AssetApi assets;
    private final JdbcTemplate db;
    private final IncidentService incidents;
    private final AlertEventRepository events;

    public WorkspaceApi(AssetApi assets, JdbcTemplate db, IncidentService incidents, AlertEventRepository events) {
        this.assets = assets;
        this.db = db;
        this.incidents = incidents;
        this.events = events;
    }

    // Match webReview's environment resolution. Never expose unscoped or ambiguous alerts.
    private static final String SCOPE = """
            from alert_events e join incident_scope s using(id)
            where coalesce(nullif(e.labels->>'environment',''),e.labels->>'argus_env') = ?
            and coalesce(nullif(e.labels->>'argus_env',''),?) = ?
            and coalesce(nullif(e.labels->>'env',''),?) = ?
            """;

    @GetMapping("/events")
    public List<Map<String,Object>> list(@RequestParam String env) {
        assets.chatAccess().requireEnvironmentRead(env);
        return db.queryForList("""
                select e.id,e.alert_name,e.starts_at,e.ends_at,e.status,e.analysis_status,
                       e.repeat_count,s.service,s.drill
                """ + SCOPE + " order by e.starts_at desc,e.id limit 200", env,env,env,env,env);
    }

    @GetMapping("/events/{id}")
    public Map<String,Object> detail(@RequestParam String env, @PathVariable UUID id) {
        var access = assets.chatAccess();
        access.requireEnvironmentRead(env);
        if (db.queryForList("select e.id " + SCOPE + " and e.id=?", UUID.class,env,env,env,env,env,id).isEmpty())
            throw new ResponseStatusException(NOT_FOUND);
        String review = incidents.webReview(id, access);
        var steps = events.steps(id).stream().map(s -> Map.of(
                "at",s.at(),"stage",s.stage(),"outcome",s.outcome(),"elapsed",s.elapsedMs())).toList();
        return Map.of("review",review,"steps",steps);
    }
}
