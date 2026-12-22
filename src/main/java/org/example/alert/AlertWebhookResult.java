package org.example.alert;

import java.util.List;
import java.util.UUID;

public record AlertWebhookResult(int accepted, int newEvents, int duplicates, int resolved, List<UUID> eventIds) {
}
