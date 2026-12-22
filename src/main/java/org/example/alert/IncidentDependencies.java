package org.example.alert;

import org.example.asset.AssetApi;
import org.example.asset.Assets;
import org.example.asset.Assets.Asset;
import org.example.asset.Assets.Kind;
import org.example.asset.Assets.Version;
import org.example.common.ApiResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

/** Advisory only. No incident mutation, tool execution or expansion of investigation scope. */
@RestController
@ConditionalOnProperty(name="alerting.enabled",havingValue="true")
public class IncidentDependencies {
    private final JdbcTemplate db;
    private final Assets assets;
    private final AssetApi api;

    public IncidentDependencies(JdbcTemplate db, Assets assets, AssetApi api) {
        this.db=db;
        this.assets=assets;
        this.api=api;
    }

    record Suggestion(UUID eventId, UUID incidentId, String sourceService, String targetService,
                      String sourceDeployment, String targetDeployment, String dependencyId,
                      long revision, long offsetMillis, String basis) {}

    private record Event(UUID id, UUID root, Instant at, String job, String instance, String service) {}

    @GetMapping("/api/incidents/{id}/dependencies")
    @Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ)
    public Object dependencies(@PathVariable UUID id, @RequestParam String environment) {
        api.chatAccess().requireEnvironmentRead(environment);
        return ApiResponse.success(suggest(id,environment));
    }

    List<Suggestion> suggest(UUID id,String environment) {
        var events=db.query("""
                select s.id,s.root_id,s.starts_at,e.labels->>'job',e.labels->>'instance',e.labels->>'service'
                from incident_scope anchor join incident_scope s on anchor.drill=s.drill
                  and s.starts_at between anchor.starts_at-interval '90 seconds' and anchor.starts_at+interval '90 seconds'
                  and (s.id=anchor.id or s.root_id<>anchor.root_id)
                join alert_events e on e.id=s.id
                where anchor.id=? and coalesce(nullif(s.environment,''),e.labels->>'argus_env')=?
                  and not exists (select from (values (e.labels->>'environment'),(e.labels->>'env'),
                    (e.labels->>'argus_env')) t(v) where v<>'' and v<>?)
                  and nullif(e.labels->>'job','') is not null and nullif(e.labels->>'instance','') is not null
                order by (s.id=anchor.id) desc,abs(extract(epoch from s.starts_at-anchor.starts_at)),s.id limit 33
                """,(r,n)->new Event(r.getObject(1,UUID.class),r.getObject(2,UUID.class),
                r.getTimestamp(3).toInstant(),r.getString(4),r.getString(5),r.getString(6)),id,environment,environment);
        if (events.size()<2 || !events.get(0).id.equals(id)) return List.of();
        Event base=events.get(0);
        var snapshot=assets.list(environment,base.at);
        Asset a=resolve(snapshot,base);
        if (a==null) return List.of();
        var edges=snapshot.values().stream().filter(v -> v.asset().kind()==Kind.DEPENDENCY && v.asset().active()
                && (a.service().equals(v.asset().service()) || a.service().equals(v.asset().targetService()))).toList();
        if (edges.isEmpty()) return List.of();
        var result=new LinkedHashMap<UUID,Suggestion>();
        for (Event other:events.subList(1,events.size())) {
            if (result.containsKey(other.root)) continue;
            Asset b=resolve(snapshot,other);
            if (b==null || a.service().equals(b.service())) continue;
            var atOther=base.at.equals(other.at)?snapshot:assets.list(environment,other.at);
            if (!a.equals(resolve(atOther,base)) || !b.equals(resolve(atOther,other))) continue;
            for (Version edge:edges) {
                var d=edge.asset();
                boolean forward=a.service().equals(d.service());
                Asset source=forward?a:b, target=forward?b:a;
                if (!source.service().equals(d.service()) || !target.service().equals(d.targetService())) continue;
                if (!List.of(a.id(),b.id(),a.host(),b.host(),a.service(),b.service(),d.id()).stream()
                        .allMatch(key -> snapshot.get(key).equals(atOther.get(key)))) continue;
                result.put(other.root,new Suggestion(other.id,other.root,d.service(),d.targetService(),
                        source.id(),target.id(),d.id(),edge.revision(),Duration.between(base.at,other.at).toMillis(),
                        "90 秒内，两个告警发生时均有唯一部署映射和相同直接依赖，未确认共同根因"));
                break;
            }
            if (result.size()==5) break;
        }
        return List.copyOf(result.values());
    }

    private static Asset resolve(Map<String,Version> snapshot,Event event) {
        Asset match=null;
        for (Version row:snapshot.values()) {
            var d=row.asset();
            if (d.kind()!=Kind.DEPLOYMENT || !d.active() || d.prometheus()==null
                    || !event.job.equals(d.prometheus().job()) || !event.instance.equals(d.prometheus().instance())) continue;
            if (match!=null || !active(snapshot.get(d.host()),Kind.HOST)
                    || !active(snapshot.get(d.service()),Kind.SERVICE)) return null;
            match=d;
        }
        if (match!=null && event.service!=null && !event.service.isEmpty() && !event.service.equals(match.service())) return null;
        return match;
    }

    private static boolean active(Version row,Kind kind) {
        return row!=null && row.asset().active() && row.asset().kind()==kind;
    }
}
