package org.example.asset;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

import static org.example.asset.Assets.*;
import static org.springframework.http.HttpStatus.BAD_REQUEST;

/** Normalizes supplied snapshots. This class never connects to a target. */
final class AssetImports {
    static final int MAX_ROWS = 200;

    record Snapshot(String source, List<Asset> assets, JsonNode prometheus, List<Target> targets) {}
    record Target(String deployment, String job, String instance) {}
    record Change(String status, Draft draft, Asset current) {}
    record Preview(List<Change> changes, List<String> warnings) {}

    private AssetImports() {}

    static Preview preview(Snapshot snapshot, Map<String, Version> current) {
        require(snapshot != null && validSource(snapshot.source));
        boolean manifest = snapshot.assets != null;
        require(manifest != (snapshot.prometheus != null));
        List<String> warnings = new ArrayList<>();
        List<Asset> proposals;
        if (manifest) {
            require(snapshot.targets == null && !snapshot.assets.isEmpty() && snapshot.assets.size() <= MAX_ROWS);
            proposals = snapshot.assets;
        } else {
            proposals = prometheus(snapshot, current, warnings);
        }

        Set<String> ids = new HashSet<>();
        List<Change> changes = new ArrayList<>();
        for (Asset next : proposals) {
            require(next != null && validId(next.id()) && next.kind() != null && ids.add(next.id()));
            Version old = current.get(next.id());
            String status = old == null ? "CREATE" : old.asset().kind() != next.kind() ? "CONFLICT"
                    : equal(old.asset(), next) ? "UNCHANGED" : "UPDATE";
            changes.add(new Change(status, new Draft(snapshot.source, old == null ? 0 : old.revision(), next),
                    old == null ? null : old.asset()));
        }
        if (manifest) {
            Map<String, Asset> combined = new HashMap<>();
            current.forEach((id,v) -> combined.put(id,v.asset()));
            proposals.forEach(a -> combined.put(a.id(), a));
            changes.replaceAll(c -> refs(c.draft.asset(), combined) ? c : new Change("CONFLICT", c.draft, c.current));
        }
        return new Preview(List.copyOf(changes), List.copyOf(warnings));
    }

    private static boolean equal(Asset a, Asset b) {
        return normalize(a).equals(normalize(b));
    }

    private static Asset normalize(Asset a) {
        return new Asset(a.id(), a.kind(), a.name(), a.active(), a.aliases() == null ? Set.of() : a.aliases(),
                a.host(), a.service(), a.prometheus(), a.loki(), a.targetService());
    }

    private static boolean kind(Map<String,Asset> combined, String id, Kind kind) {
        return id != null && combined.containsKey(id) && combined.get(id).kind() == kind;
    }

    private static boolean refs(Asset a, Map<String,Asset> combined) {
        return switch (a.kind()) {
            case DEPLOYMENT -> kind(combined,a.host(),Kind.HOST) && kind(combined,a.service(),Kind.SERVICE);
            case DEPENDENCY -> kind(combined,a.service(),Kind.SERVICE)
                    && kind(combined,a.targetService(),Kind.SERVICE) && !Objects.equals(a.service(),a.targetService());
            default -> true;
        };
    }

    private static List<Asset> prometheus(Snapshot s, Map<String,Version> current, List<String> warnings) {
        require(s.targets != null && !s.targets.isEmpty() && s.targets.size() <= MAX_ROWS);
        JsonNode data = s.prometheus.path("data").path("activeTargets");
        require("success".equals(s.prometheus.path("status").asText()) && data.isArray() && data.size() <= 2000);
        Map<Labels,List<JsonNode>> byLabel = new HashMap<>();
        for (JsonNode row : data) {
            JsonNode labels = row.path("labels");
            var key = new Labels(labels.path("job").asText(), labels.path("instance").asText(), null);
            byLabel.computeIfAbsent(key,k -> new ArrayList<>()).add(row);
        }
        List<Asset> assets = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        Set<Labels> bindings = new HashSet<>();
        for (Target t : s.targets) {
            require(t != null && validId(t.deployment) && ids.add(t.deployment) && validId(t.job)
                    && t.instance != null && t.instance.matches("[A-Za-z0-9_.:-]{1,100}"));
            Labels binding = new Labels(t.job,t.instance,null);
            require(bindings.add(binding));
            Version prior = current.get(t.deployment);
            require(prior != null && prior.asset().kind() == Kind.DEPLOYMENT && prior.asset().active());
            var matched = byLabel.getOrDefault(binding, List.of());
            if (matched.size() != 1 || !"up".equals(matched.get(0).path("health").asText())) {
                warnings.add(t.deployment + (matched.size() > 1 ? " DUPLICATE_TARGET"
                        : matched.isEmpty() ? " TARGET_MISSING" : " TARGET_NOT_UP"));
                continue;
            }
            Asset a = prior.asset();
            assets.add(new Asset(a.id(),a.kind(),a.name(),a.active(),a.aliases(),a.host(),a.service(),
                    binding,a.loki(),a.targetService()));
        }
        return assets;
    }

    static void require(boolean valid) {
        if (!valid) throw new ResponseStatusException(BAD_REQUEST);
    }
}
