package org.example.asset;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import java.time.Instant;
import java.util.UUID;
import org.example.asset.DeploymentInvestigation.Source;
import org.example.asset.OperationTask.Intent;
import org.example.asset.OperationTask.Scope;
import static org.junit.jupiter.api.Assertions.*;

class OperationTaskTest {
    @Test void requestIdSurvivesWorkerHandoffWithoutEvidenceCollection() {
        OperationTask task;
        try (var ignored = MDC.putCloseable("traceId", "manual-query")) {
            var end = Instant.now();
            task = new OperationTask(Source.MANUAL_API, "reader", OperationTask.correlationId(), null, null,
                    Intent.INVESTIGATE, "lab", "cache", "cache-1", end.minusSeconds(600), end);
        }
        assertEquals("manual-query", task.requestId());
        assertNull(task.session());
        task.require(Scope.PROMETHEUS_UP);
        assertThrows(IllegalStateException.class, () -> task.require(Scope.REVIEW_WRITE));
    }

    @Test void durableAttemptWinsOverNestedLoggingContext() {
        var event = UUID.randomUUID();
        org.example.common.RequestEvidence.alertAttempt(event, 2, () -> {
            MDC.put("traceId", "nested-logger");
            assertEquals("alert-" + event + "-2", OperationTask.correlationId());
        });
    }

    @Test void conversationCannotEscalate() {
        for (Intent intent : new Intent[]{Intent.ASSET, Intent.CONSULT, Intent.CHANGE, Intent.REVIEW}) {
            var task = OperationTask.web("alice", "private-session", intent, null, null, null,
                    intent == Intent.REVIEW ? UUID.randomUUID() : null);
            assertThrows(IllegalStateException.class, () -> task.require(Scope.PROMETHEUS_UP));
            assertThrows(IllegalStateException.class, () -> task.require(Scope.REVIEW_WRITE));
            assertFalse(task.toString().contains("alice"));
            assertFalse(task.toString().contains("private-session"));
        }
        assertThrows(IllegalArgumentException.class, () -> OperationTask.web("alice", "s", Intent.REVIEW_EDIT,
                null, null, null, UUID.randomUUID()));
    }

    @Test void incompleteTasksAreRejected() {
        var now = Instant.now();
        assertThrows(IllegalArgumentException.class, () -> OperationTask.web("actor", "s", Intent.REVIEW, null, null, null, null));
        assertThrows(IllegalArgumentException.class, () -> OperationTask.web(null, "s", Intent.ASSET, null, "cache", null, null));
        assertThrows(IllegalArgumentException.class, () -> new OperationTask(Source.ALERT, "worker", "t", null, null,
                Intent.INVESTIGATE, "lab", "cache", "one", now.minusSeconds(600), now));
        assertThrows(IllegalArgumentException.class, () -> new OperationTask(Source.WEB, "user", "t", "s", null,
                Intent.INVESTIGATE, "lab", "cache", "one", now.minusSeconds(3601), now));
        assertThrows(IllegalArgumentException.class, () -> new OperationTask(Source.FEISHU, "user", "t", "s", UUID.randomUUID(),
                Intent.REVIEW, null, null, null, now.minusSeconds(600), now));
    }
}
