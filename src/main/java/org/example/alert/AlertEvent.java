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
        String value) {
}
