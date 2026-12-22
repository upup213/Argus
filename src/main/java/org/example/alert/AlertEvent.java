package org.example.alert;

import java.time.Instant;
import java.util.Map;

public record AlertEvent(
        String eventKey,
        String fingerprint,
        String alertName,
        String status,
        String severity,
        Instant startsAt,
        Instant endsAt,
        Map<String, String> labels,
        Map<String, String> annotations,
        String generatorUrl,
                                                                      String value,
        String correlationKey,
        boolean correlationTrusted) {

    /**
     * Compatibility constructor for callers that only have the original
     * Alertmanager event fields. Such events keep the precise event de-dup
     * behaviour and are deliberately excluded from automatic correlation.
     */
    public AlertEvent(String eventKey, String fingerprint, String alertName, String status,
                      String severity, Instant startsAt, Instant endsAt,
                      Map<String, String> labels, Map<String, String> annotations,
                      String generatorUrl, String value) {
        this(eventKey, fingerprint, alertName, status, severity, startsAt, endsAt,
                labels, annotations, generatorUrl, value, null, false);
    }
}
