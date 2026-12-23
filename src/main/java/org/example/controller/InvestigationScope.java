package org.example.controller;

import org.example.asset.AssetApi.ChatAccess;
import org.example.asset.Assets;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/** Only uniquely bound events in the selected environment may influence a Web investigation. */
@Component
@ConditionalOnProperty(name="alerting.enabled", havingValue="true")
class InvestigationScope {
    record Target(String service, String id, long revision, long serviceRevision, long hostRevision,
                  String job, String instance) {}
    record Event(UUID id, UUID root, String name, Instant at, Target target) {}
    record Group(List<Event> members) {
        Event first() { return members.get(0); }
        boolean contains(String id) { return members.stream().anyMatch(e -> e.id.toString().equalsIgnoreCase(id)); }
    }
    record Snapshot(List<Target> targets, List<Group> groups) {}
    private final Assets assets;
    private final JdbcTemplate db;

    InvestigationScope(Assets assets, JdbcTemplate db) {
        this.assets = assets;
        this.db = db;
    }

    Snapshot read(ChatAccess access, String env, Instant start, Instant end, boolean withEvents) {
        access.investigationEnvironment(env);
        var rows = assets.list(env,null);
        var targets = new ArrayList<Target>();
        Set<List<String>> edges = new HashSet<>();
        for (var row : rows.values()) {
            var d = row.asset();
            if (!d.active()) continue;
            if (d.kind() == Assets.Kind.DEPENDENCY) edges.add(List.of(d.service(), d.targetService()));
            if (d.kind() != Assets.Kind.DEPLOYMENT || d.host() == null || d.service() == null) continue;
            var host = rows.get(d.host());
            var service = rows.get(d.service());
            if (host == null || service == null || !host.asset().active() || !service.asset().active()
                    || service.asset().kind()!=Assets.Kind.SERVICE || host.asset().kind()!=Assets.Kind.HOST) continue;
            var p = d.prometheus();
            targets.add(new Target(d.service(),d.id(),row.revision(),service.revision(),host.revision(),
                    p == null ? null : p.job(),p == null ? null : p.instance()));
        }
        targets.sort(Comparator.comparing(Target::id));
        if (!withEvents) return new Snapshot(targets,List.of());
        var events = db.query("""
                select s.id,s.root_id,s.alert_name,s.starts_at,e.labels->>'job',e.labels->>'instance',
                       e.labels->>'service',e.labels->>'deployment'
                from incident_scope s join alert_events e on s.id=e.id
                where s.environment=? and not s.drill and s.starts_at<=?
                and (s.starts_at>=? or e.status='firing' or e.ends_at>=?)
                and coalesce(e.labels->>'env',?)=? and coalesce(e.labels->>'argus_env',?)=?
                order by s.starts_at desc,s.id limit 101
                """, (rs,n) -> {
            String job=rs.getString(5), instance=rs.getString(6), service=rs.getString(7), deployment=rs.getString(8);
            if (job == null || instance == null) return null;
            var matches = targets.stream().filter(t -> job.equals(t.job) && instance.equals(t.instance)).toList();
            if (matches.size()!=1) return null;
            Target t = matches.get(0);
            if ((service != null && !service.equals(t.service) && !service.equals(job))
                    || (deployment != null && !deployment.equals(t.id))) return null;
            String name=rs.getString(3);
            return new Event(rs.getObject(1,UUID.class),rs.getObject(2,UUID.class),
                    name.matches("[a-zA-Z0-9_:-]{1,96}") ? name : "告警",rs.getTimestamp(4).toInstant(),t);
        },env,Timestamp.from(end),Timestamp.from(start),Timestamp.from(start),env,env,env,env);
        if (events.size()>100) throw new IllegalStateException("Too many events");
        return new Snapshot(targets,group(events.stream().filter(Objects::nonNull).toList(),edges));
    }

    static List<Group> group(List<Event> events, Set<List<String>> edges) {
        // Time or a common dependency alone is insufficient. Require the recorded incident relation too.
        List<Group> result=new ArrayList<>();
        for (var incident : events.stream().collect(Collectors.groupingBy(Event::root,LinkedHashMap::new,
                Collectors.toList())).values()) {
            Event root = incident.stream().filter(e -> e.root.equals(e.id)).findFirst().orElse(null);
            List<Event> linked = new ArrayList<>();
            for (var event : incident) {
                if (root!=null && Math.abs(event.at.getEpochSecond()-root.at.getEpochSecond())<=120 &&
                        (event.target.equals(root.target)
                         || edges.contains(List.of(root.target.service,event.target.service))
                         || edges.contains(List.of(event.target.service,root.target.service)))) linked.add(event);
                else result.add(new Group(List.of(event)));
            }
            if (!linked.isEmpty()) result.add(new Group(linked));
        }
        return result;
    }

    List<Target> named(ChatAccess access,String env,String name,List<Target> visible) {
        if (name == null) return visible;
        var rows = assets.list(access.investigationEnvironment(env),null);
        return visible.stream().filter(t -> {
            var s=rows.get(t.service).asset();
            return name.equals(t.id) || name.equals(t.service) || name.equalsIgnoreCase(s.name())
                    || (s.aliases()!=null && s.aliases().stream().anyMatch(name::equalsIgnoreCase));
        }).toList();
    }
}
