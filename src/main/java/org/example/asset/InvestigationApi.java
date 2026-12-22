package org.example.asset;

import org.example.common.RequestEvidence;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.UUID;

import static org.springframework.http.HttpStatus.*;

@RestController
@ConditionalOnProperty(name="alerting.enabled", havingValue="true")
public class InvestigationApi {
    public record Request(String environment, String service, String deployment, UUID eventId, Integer minutes) {}

    private final AssetApi assets;
    private final DeploymentInvestigation investigation;

    public InvestigationApi(AssetApi assets, DeploymentInvestigation investigation) {
        this.assets = assets;
        this.investigation = investigation;
    }

    @PostMapping("/api/ai_ops/investigate")
    public DeploymentInvestigation.Result investigate(@RequestBody Request request) {
        try {
            var access = assets.chatAccess();
            RequestEvidence.route("INVESTIGATE");
            var window = Duration.ofMinutes(request.minutes() == null ? 10 : request.minutes());
            DeploymentInvestigation.Task task;
            if (request.eventId() != null) {
                if (request.environment() != null || request.service() != null || request.deployment() != null)
                    throw new ResponseStatusException(BAD_REQUEST, "事件与显式部署参数不能同时提供。");
                task = investigation.forManualEvent(access, request.eventId(), window);
            } else {
                if (!Assets.validId(request.environment()))
                    throw new ResponseStatusException(BAD_REQUEST, "请提供环境。");
                task = investigation.forName(access, DeploymentInvestigation.Source.MANUAL_API, null,
                        request.service(), request.environment(), request.deployment(), window);
            }
            return investigation.execute(task).result();
        } catch (DeploymentInvestigation.Clarification e) {
            RequestEvidence.route("CLARIFY");
            throw new ResponseStatusException(UNPROCESSABLE_ENTITY, e.getMessage());
        } catch (ResponseStatusException e) {
            RequestEvidence.route(e.getStatusCode().value() == 403 ? "DENIED" : "CLARIFY");
            throw e;
        }
    }
}
