package org.example.agent.aiops;

import org.example.asset.DeploymentInvestigation;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.web.server.ResponseStatusException;

import java.util.concurrent.atomic.AtomicBoolean;

/** Registers only the admitted alert read and binds every call to its server-side task. */
public final class DeploymentAlertTool {
    static final String NAME = "queryDeploymentAvailability";
    private final DeploymentInvestigation investigation;
    private final DeploymentInvestigation.Task task;
    private final AtomicBoolean attempted = new AtomicBoolean();

    DeploymentAlertTool(DeploymentInvestigation investigation, DeploymentInvestigation.Task task) {
        if (task.source() != DeploymentInvestigation.Source.ALERT || task.eventId() == null)
            throw new IllegalArgumentException("An automatic alert task is required");
        this.investigation = investigation;
        this.task = task;
    }

    String eventId() { return task.eventId().toString(); }

    boolean admitted() {
        try { investigation.authorize(task); return true; }
        catch (ResponseStatusException | DeploymentInvestigation.Clarification denied) { return false; }
    }

    public record Evidence(String status, long successful, int sampleCount, String start, String end) {}

    @Tool(description="Read the fixed alert deployment's Prometheus scrape status for the configured event window.")
    public Evidence queryDeploymentAvailability(String eventId) {
        if (!eventId().equals(eventId) || !attempted.compareAndSet(false, true))
            return new Evidence("DENIED", 0, 0, "", "");
        try {
            var result = investigation.execute(task).result();
            return new Evidence(result.status(), result.successful(), result.samples(), task.start().toString(), task.end().toString());
        } catch (ResponseStatusException | DeploymentInvestigation.Clarification denied) {
            return new Evidence("DENIED", 0, 0, "", "");
        }
    }
}
