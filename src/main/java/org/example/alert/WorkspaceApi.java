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
    private static final String FROM = " from alert_events e join incident_scope s using(id) ";
    private static final String FILTER = """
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
                """ + FROM + FILTER + " order by e.starts_at desc,e.id limit 200", env,env,env,env,env);
    }

    @GetMapping("/events/{id}/summary")
    public Map<String,Object> summary(@RequestParam String env, @PathVariable UUID id) {
        assets.chatAccess().requireEnvironmentRead(env);
        return db.queryForList("""
                select e.id,e.alert_name,e.starts_at,e.ends_at,e.status,e.analysis_status,
                       e.repeat_count,s.service,s.drill
                """ + FROM + FILTER + " and e.id=?",env,env,env,env,env,id)
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
    }

    @GetMapping("/events/{id}")
    public Map<String,Object> detail(@RequestParam String env, @PathVariable UUID id) {
        var access = assets.chatAccess();
        access.requireEnvironmentRead(env);
        if (db.queryForList("select e.id " + FROM + FILTER + " and e.id=?", UUID.class,env,env,env,env,env,id).isEmpty())
            throw new ResponseStatusException(NOT_FOUND);
        String review = incidents.webReview(id, access);
        var related = db.queryForList("select e.id,e.alert_name " + FROM + FILTER
                + " and s.root_id=(select root_id from incident_scope where id=?) and e.id<>? order by e.starts_at",
                env,env,env,env,env,id,id);
        var reports = db.queryForList("select e.analysis_report " + FROM + FILTER
                + " and e.id=? and e.analysis_status='succeeded'", String.class,env,env,env,env,env,id);
        var steps = events.steps(id).stream().map(s -> Map.of(
                "round",s.round(),"attempt",s.attempt(),"at",s.at(),"stage",s.stage(),"outcome",s.outcome(),"elapsed",s.elapsedMs())).toList();
        return Map.of("review",review,"steps",steps,"related",related,
                "report",reports.isEmpty() ? "" : redact(reports.get(0)));
    }

    static String redact(String text) {
        if (text == null) return "";
        return text.replaceAll("(?s)-----BEGIN [^-]*PRIVATE KEY-----.*?(?:-----END [^-]*PRIVATE KEY-----|$)", "[已隐藏]")
                .replaceAll("(?im)^.*(?:password|passwd|secret|authorization|cookie|credential|token|api[_ -]?key|bearer|密码|密钥|令牌|口令|sk-[a-z0-9_-]{8,}).*$","[已隐藏敏感行]")
                .replaceAll("(?i)\\b(?:https?|jdbc|redis|amqps?|postgresql|mysql)://[^\\s]+","[地址]")
                .replaceAll("\\b(?:[0-9]{1,3}\\.){3}[0-9]{1,3}(:[0-9]+)?\\b","[地址]")
                .replaceAll("[\\w.+-]+@[\\w.-]+","[邮箱]");
    }

    @GetMapping("/experience")
    public List<Map<String,Object>> experience(@RequestParam String env) {
        assets.chatAccess().requireEnvironmentRead(env);
        return db.query("""
                select e.id,e.alert_name,h.version,h.cause,h.applies_when,h.remedy,h.verification
                """ + FROM + """
                join lateral (select * from incident_history where root_id=e.id order by version desc limit 1) h on true
                """ + FILTER + """
                 and s.root_id=e.id and not s.drill
                 and h.action in ('CONFIRM','CORRECT')
                 order by h.recorded_at desc limit 100
                """, (rs,n) -> Map.<String,Object>of("id",rs.getString(1),"name",rs.getString(2),
                "version",rs.getInt(3),"cause",redact(rs.getString(4)),"applies",redact(rs.getString(5)),
                "remedy",redact(rs.getString(6)),"verification",redact(rs.getString(7))),env,env,env,env,env);
    }
}
