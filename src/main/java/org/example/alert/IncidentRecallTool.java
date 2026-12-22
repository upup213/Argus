package org.example.alert;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.ai.tool.annotation.Tool;

/** Construct only for the authorized event. The caller cannot supply an event, scope or exception. */
public final class IncidentRecallTool {
    private final IncidentService incidents;
    private final UUID event;
    public static final String NAME = "recallIncidentReferences";
    private final java.util.function.Supplier<Set<String>> observed;
    public record Reference(UUID id, int version, boolean exceptionMatches) {}
    public record References(String status, java.util.List<Reference> cases) {}

    IncidentRecallTool(IncidentService incidents, UUID event, Set<String> observed) {
        this(incidents, event, () -> Set.copyOf(observed));
    }

    IncidentRecallTool(IncidentService incidents, UUID event, java.util.function.Supplier<Set<String>> observed) {
        this.incidents = Objects.requireNonNull(incidents);
        this.event = Objects.requireNonNull(event);
        this.observed = Objects.requireNonNull(observed);
    }

    public String recallConfirmedIncidents() {
        var types = Set.copyOf(observed.get());
        return IncidentService.appendix(incidents.recallForInvestigation(event, types), types);
    }

    @Tool(name=NAME, description="读取当前事件授权范围内的已确认案例编号、修订及异常是否匹配。仅供参考。")
    public References recallIncidentReferences() {
        var types = Set.copyOf(observed.get());
        if (types.isEmpty()) return new References("DENIED", java.util.List.of());
        try {
            var cases = incidents.recallForInvestigation(event, types).stream()
                    .map(c -> new Reference(c.id(), c.version(), types.contains(c.errorCode()))).toList();
            return new References(cases.isEmpty() ? "EMPTY" : "OK", cases);
        } catch (org.springframework.dao.DataAccessException unavailable) {
            return new References("UNAVAILABLE", java.util.List.of());
        }
    }
}
