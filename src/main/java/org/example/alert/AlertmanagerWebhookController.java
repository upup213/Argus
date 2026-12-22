package org.example.alert;

import org.example.common.ApiResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/alerts")
@ConditionalOnProperty(prefix = "alerting", name = "enabled", havingValue = "true")
public class AlertmanagerWebhookController {

    private final AlertmanagerWebhookService webhookService;
    private final AlertEventRepository repository;

    public AlertmanagerWebhookController(AlertmanagerWebhookService webhookService,
                                         AlertEventRepository repository) {
        this.webhookService = webhookService;
        this.repository = repository;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AlertWebhookResult>> receive(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody AlertmanagerWebhook webhook) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(ApiResponse.success(webhookService.accept(authorization, webhook)));
    }

    @GetMapping("/{eventId}/trace")
    public ResponseEntity<?> trace(@PathVariable UUID eventId) {
        if (repository.findById(eventId) == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(ApiResponse.success(java.util.Map.of(
                "traceId", eventId, "steps", repository.steps(eventId))));
    }

    @GetMapping("/{eventId}")
    public ResponseEntity<ApiResponse<AlertEventRepository.AlertEventView>> getEvent(@PathVariable UUID eventId) {
        AlertEventRepository.AlertEventView event = repository.findById(eventId);
        if (event == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, "alert event not found"));
        }
        return ResponseEntity.ok(ApiResponse.success(event));
    }
}
