package org.example.asset;

import java.util.List;
import java.util.Set;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

public final class ManualSearchTool {
    private final ManualCatalog manuals;
    private final Set<String> environments;

    private final String actor;
    public String actor() { return actor; }
    ManualSearchTool(ManualCatalog manuals, Set<String> environments) {
        this(manuals, environments, null);
    }
    ManualSearchTool(ManualCatalog manuals, Set<String> environments, String actor) {
        this.actor = actor;
        this.manuals=manuals;
        this.environments=Set.copyOf(environments);
    }

    public record Result(String status, List<ManualCatalog.Hit> hits) {}

    /** Only infer an environment when the authorized set has one member. */
    public Result consult(String environment, String query) {
        String selected = environment == null && environments.size() == 1 ? environments.iterator().next() : environment;
        return search(selected, query);
    }

    @Tool(name="searchManagedManuals", description="在已授权环境中查询当前生效的内部手册及版本出处")
    public Result search(@ToolParam(description="明确指定的环境") String environment,
                         @ToolParam(description="关键词或排障问题") String query) {
        if (environment == null || environment.isBlank()) return new Result("ENVIRONMENT_REQUIRED",List.of());
        if (!environments.contains(environment)) return new Result("FORBIDDEN",List.of());
        if (query == null || query.isBlank() || query.length()>512) return new Result("INVALID_QUERY",List.of());
        var hits=manuals.search(environment,query,5);
        return new Result(hits.isEmpty() ? "NO_MATCH" : "FOUND",hits);
    }
}
