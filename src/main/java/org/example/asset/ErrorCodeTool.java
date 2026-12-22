package org.example.asset;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Set;

/** A request-bound read-only tool. Authorized environments are supplied by application code. */
public final class ErrorCodeTool {
    private final Assets assets;
    private final Set<String> environments;

    ErrorCodeTool(Assets assets, Set<String> environments) {
        this.assets = assets;
        this.environments = Set.copyOf(environments);
    }

    public record Choice(String environment, String deployment) {}
    public record Lookup(String status, String environment, List<Choice> choices, Assets.ErrorLookup definition) {}

    @Tool(name = "lookupErrorCode", description = "按授权环境中的服务名或别名和部署修订查业务错误码，不访问现场")
    public Lookup lookup(@ToolParam(description = "服务名称或别名") String service,
                         @ToolParam(description = "非负业务错误码") int code,
                         @ToolParam(description = "已知环境", required = false) String environment,
                         @ToolParam(description = "已知部署 ID", required = false) String deployment,
                         @ToolParam(description = "ISO 8601 历史时间", required = false) String at) {
        if (environments.isEmpty() || (environment != null && !environments.contains(environment))) {
            return status("FORBIDDEN");
        }
        if (service == null || service.isBlank() || code < 0 ||
                (deployment != null && !Assets.validId(deployment))) return status("INVALID_INPUT");
        final Instant when;
        try { when = at == null ? null : Instant.parse(at); }
        catch (DateTimeParseException e) { return status("INVALID_INPUT"); }
        return assets.lookupErrorForService(environment == null ? environments : Set.of(environment),
                service, deployment, when, code);
    }

    static Lookup status(String status) {
        return new Lookup(status, null, List.of(), null);
    }
}
