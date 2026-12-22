package org.example.alert;

import io.micrometer.core.instrument.MeterRegistry;
import org.example.common.BizException;
import org.example.common.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
@ConditionalOnProperty(prefix = "alerting", name = "enabled", havingValue = "true")
public class AlertmanagerWebhookService {

    private final AlertEventRepository repository;
    private final MeterRegistry meterRegistry;
    private final byte[] expectedToken;
    private final boolean analysisEnabled;
    private final DatabaseSnapshots snapshots;
    @Value("${alerting.analysis.deployment-scoped:false}")
    private boolean deploymentScoped;
    @Value("${alerting.analysis.correlation:false}")
    private boolean correlation;

    public AlertmanagerWebhookService(DatabaseSnapshots snapshots, AlertEventRepository repository,
                                      MeterRegistry meterRegistry,
                                      @Value("${alerting.webhook-token:}") String webhookToken,
                                      @Value("${alerting.analysis.enabled:false}") boolean analysisEnabled) {
        if (webhookToken == null || webhookToken.isBlank()) {
            throw new IllegalStateException("alerting.webhook-token must be set when alerting is enabled");
        }
        this.snapshots = snapshots;
        this.repository = repository;
        this.meterRegistry = meterRegistry;
        this.expectedToken = webhookToken.getBytes(StandardCharsets.UTF_8);
        this.analysisEnabled = analysisEnabled;
    }

    @org.springframework.transaction.annotation.Transactional
    public AlertWebhookResult accept(String authorization, AlertmanagerWebhook webhook) {
        String suppliedToken = authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7)
                ? authorization.substring(7).trim() : null;
        if (suppliedToken == null || !MessageDigest.isEqual(
                expectedToken, suppliedToken.getBytes(StandardCharsets.UTF_8))) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "unauthorized");
        }
        if (webhook == null || webhook.alerts() == null || webhook.alerts().size() > 100) {
            throw new BizException(ErrorCode.BAD_REQUEST, "invalid alertmanager payload");
        }

        int created = 0;
        int duplicates = 0;
        int resolved = 0;
        Set<UUID> eventIds = new LinkedHashSet<>();
        for (AlertmanagerWebhook.Alert alert : webhook.alerts()) {
            AlertEvent event = normalize(webhook.status(), alert, webhook.groupLabels());
            AlertEventRepository.UpsertResult stored = repository.upsert(event, analysisEnabled);
            eventIds.add(stored.id());
            String requestId = org.slf4j.MDC.get("traceId");
            try (var trace = repository.trace(stored.id(), 0)) {
                trace.step("webhook", event.status(), 0, 0,
                        "requestId=" + requestId + " inserted=" + stored.inserted());
            }
            if (stored.inserted()) {
                if (analysisEnabled && !deploymentScoped) snapshots.schedule(stored.id(),event);
                created++;
                meterRegistry.counter("argus.alert.events", "result", "new", "severity", safeSeverity(event.severity())).increment();
            } else {
                duplicates++;
                meterRegistry.counter("argus.alert.events", "result", "duplicate", "severity", safeSeverity(event.severity())).increment();
            }
            if ("resolved".equals(event.status())) {
                resolved++;
            }
        }
        meterRegistry.counter("argus.alert.webhooks", "result", "accepted").increment();
        return new AlertWebhookResult(webhook.alerts().size(), created, duplicates, resolved, List.copyOf(eventIds));
    }

    private AlertEvent normalize(String webhookStatus, AlertmanagerWebhook.Alert alert, Map<String,String> group) {
        if (alert == null || alert.labels() == null || alert.labels().isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "alert labels are required");
        }
        String alertName = alert.labels().get("alertname");
        if (alertName == null || alertName.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "alertname label is required");
        }
        alertName = alertName.substring(0, Math.min(alertName.length(), 255));

        String status = alert.status() == null || alert.status().isBlank() ? webhookStatus : alert.status();
        if (!"firing".equalsIgnoreCase(status) && !"resolved".equalsIgnoreCase(status)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "alert status must be firing or resolved");
        }
        status = status.toLowerCase(Locale.ROOT);

        Instant startsAt = parseTime(alert.startsAt(), "startsAt");
        Instant endsAt = parseOptionalTime(alert.endsAt());
        if ("firing".equals(status)) {
            endsAt = null;
        }
        String fingerprint = alert.fingerprint();
        if (fingerprint == null || fingerprint.isBlank()) {
            fingerprint = sha256(canonicalLabels(alert.labels()));
        }
        if (fingerprint.length() > 255) {
            fingerprint = sha256(fingerprint);
        }
        String eventKey = sha256(fingerprint + "|" + startsAt);
        Map<String, String> labels = normalizeMetadata(alert.labels(), 64, 128, 256, "labels");
        Map<String, String> annotations = normalizeMetadata(alert.annotations(), 32, 128, 2048, "annotations");
        String key = correlation && !deploymentScoped && analysisEnabled && alert.labels().size()==labels.size()
                && alert.labels().keySet().stream().allMatch(k -> k.length()<=128)
                ? correlationKey(labels, annotations, group) : null;
        return new AlertEvent(eventKey, fingerprint, alertName, status,
                normalizedSeverity(alert.labels().get("severity")), startsAt, endsAt, labels, annotations,
                alert.generatorURL(), alert.value(), key, key != null);
    }

    // Only authenticated, explicit scope labels can suppress a separate investigation.
    String correlationKey(Map<String,String> labels, Map<String,String> annotations, Map<String,String> group) {
        var fields = new TreeMap<String,String>();
        for (String name : List.of("service","environment","instance","job","cluster","namespace",
                "tenant","deployment","version","drill","symptom","correlation_id","argus_env","env")) {
            String value = labels.getOrDefault(name, "");
            if (group != null && group.containsKey(name) && !value.equals(group.get(name))) return null;
            if (value.length() >= 256 || value.chars().anyMatch(Character::isISOControl)) return null;
            fields.put(name, value);
        }
        String environment = fields.get("environment");
        if (environment.isBlank() || fields.get("service").isBlank() || fields.get("instance").isBlank()
                || (fields.get("symptom").isBlank() && fields.get("correlation_id").isBlank())
                || !environment.equals(labels.getOrDefault("argus_env", environment))
                || !environment.equals(labels.getOrDefault("env", environment))) return null;
        if (annotations.getOrDefault("businessTraceId","").length()>=2048
                || annotations.getOrDefault("drill","").length()>=2048) return null;
        fields.put("annotationDrill", annotations.getOrDefault("drill",""));
        fields.put("trace", annotations.getOrDefault("businessTraceId",""));
        return sha256(fields.entrySet().stream().map(e -> e.getKey()+"="+e.getValue().length()+":"+e.getValue())
                .collect(Collectors.joining()));
    }

    private Map<String, String> normalizeMetadata(Map<String, String> values, int maxEntries,
                                                   int maxKeyChars, int maxValueChars, String field) {
        if (values == null || values.isEmpty()) {
            return Map.of();
        }
        if (values.size() > maxEntries) {
            throw new BizException(ErrorCode.BAD_REQUEST, "too many alert " + field);
        }
        Map<String, String> normalized = new java.util.LinkedHashMap<>();
        values.forEach((key, value) -> {
            if (key == null || key.isBlank()) {
                throw new BizException(ErrorCode.BAD_REQUEST, "invalid alert " + field);
            }
            String safeKey = key.substring(0, Math.min(key.length(), maxKeyChars));
            String safeValue = value == null ? "" : value.substring(0, Math.min(value.length(), maxValueChars));
            normalized.put(safeKey, safeValue);
        });
        return Map.copyOf(normalized);
    }

    private String normalizedSeverity(String severity) {
        String safe = safeSeverity(severity);
        return "unknown".equals(safe) ? null : safe;
    }

    private Instant parseTime(String value, String field) {
        try {
            return Instant.parse(value);
        } catch (Exception e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "invalid alert " + field);
        }
    }

    private Instant parseOptionalTime(String value) {
        if (value == null || value.isBlank() || value.startsWith("0001-01-01")) {
            return null;
        }
        try {
            return Instant.parse(value);
        } catch (Exception e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "invalid alert endsAt");
        }
    }

    private String canonicalLabels(Map<String, String> labels) {
        return new TreeMap<>(labels).entrySet().stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(Collectors.joining("|"));
    }

    private String sha256(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    private String safeSeverity(String severity) {
        if (severity == null) return "unknown";
        return switch (severity.toLowerCase(Locale.ROOT)) {
            case "critical", "warning", "info", "page" -> severity.toLowerCase(Locale.ROOT);
            default -> "unknown";
        };
    }
}
