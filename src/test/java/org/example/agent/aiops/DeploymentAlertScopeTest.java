package org.example.agent.aiops;

import com.alibaba.cloud.ai.graph.agent.interceptor.ToolCallRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.asset.DeploymentInvestigation;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.http.HttpStatus.FORBIDDEN;

class DeploymentAlertScopeTest {
    private final DeploymentInvestigation service = mock(DeploymentInvestigation.class);
    private final DeploymentInvestigation.Task task = mock(DeploymentInvestigation.Task.class);
    private final UUID event = UUID.randomUUID();

    private AiOpsExecutionContext context() {
        when(task.source()).thenReturn(DeploymentInvestigation.Source.ALERT);
        when(task.eventId()).thenReturn(event);
        return AiOpsExecutionContext.forDeploymentAlert((s,o,r,n,d) -> {}, service, task);
    }

    @Test void registerNothingWhenAuthorizationIsRevokedBeforeAgentCreation() {
        var context = context();
        when(service.authorize(task)).thenThrow(new ResponseStatusException(FORBIDDEN));
        assertThat(context.deploymentTools()).isEmpty();
        assertThat(context.deploymentPlan()).isEmpty();
        verify(service, never()).execute(any());
    }

    @Test void checkAuthorizationAgainAtExecutionAndSuppressDuplicateDispatch() {
        var context = context();
        var tool = (DeploymentAlertTool) context.deploymentTools()[0];
        when(service.execute(task)).thenThrow(new ResponseStatusException(FORBIDDEN));
        assertThat(tool.queryDeploymentAvailability(UUID.randomUUID().toString()).status()).isEqualTo("DENIED");
        verify(service, never()).execute(any());
        assertThat(tool.queryDeploymentAvailability(event.toString()).status()).isEqualTo("DENIED");
        assertThat(tool.queryDeploymentAvailability(event.toString()).status()).isEqualTo("DENIED");
        verify(service, times(1)).execute(task);
    }

    @Test void rejectExtraScopeAndLegacyQueriesBeforeCallingAnyHandler() {
        var context = context();
        context.deploymentTools();
        var mapper = new ObjectMapper();
        var pool = Executors.newSingleThreadExecutor();
        try {
            var interceptor = new PlanEnforcementInterceptor(context,
                    new AiOpsPlanValidator(Set.of("queryMetricRange", DeploymentAlertTool.NAME), mapper), mapper, pool);
            var allowed = context.deploymentPlan().orElseThrow();
            context.updatePlan(allowed);
            String extra = mapper.writeValueAsString(Map.of("eventId", event.toString(), "environment", "shadow"));
            assertThat(interceptor.interceptToolCall(request(DeploymentAlertTool.NAME, extra),
                    r -> { throw new AssertionError("Unexpected tool handler"); }).getResult()).contains("PLAN_MISMATCH");
            var second = context();
            second.deploymentTools();
            var check = new PlanEnforcementInterceptor(second,
                    new AiOpsPlanValidator(Set.of("queryMetricRange"), mapper), mapper, pool);
            second.updatePlan(new AiOpsPlan("EXECUTE", "untrusted", List.of("queryMetricRange"), Map.of()));
            assertThat(check.interceptToolCall(request("queryMetricRange", "{}"),
                    r -> { throw new AssertionError("Unexpected legacy tool handler"); }).getResult()).contains("PLAN_MISMATCH");
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw new AssertionError(ex);
        } finally {
            pool.shutdownNow();
        }
    }

    private ToolCallRequest request(String name, String arguments) {
        return ToolCallRequest.builder().toolName(name).arguments(arguments).toolCallId("fixture").context(Map.of()).build();
    }
}
