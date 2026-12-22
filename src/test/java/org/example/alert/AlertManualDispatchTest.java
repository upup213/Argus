package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.example.service.AiOpsService;
import org.example.service.ChatService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AlertManualDispatchTest {
    @Test void dispatchAddsManualReferenceAndPassesExcerptToSupervisor() throws Exception {
        var repository=mock(AlertEventRepository.class);
        var trace=mock(AgentTrace.class);
        var lookup=mock(AlertManualLookup.class);
        var ai=mock(AiOpsService.class);
        var chat=mock(ChatService.class);
        var model=mock(ChatModel.class);
        var executor=mock(ThreadPoolTaskExecutor.class);
        when(executor.getMaxPoolSize()).thenReturn(1);
        doAnswer(call -> {call.getArgument(0,Runnable.class).run(); return null;})
                .when(executor).execute(any(Runnable.class));
        var claim=new AlertEventRepository.AlertAnalysisClaim(UUID.randomUUID(),"PoolFull","warn",Instant.now(),
                "{\"job\":\"seckill\",\"instance\":\"one\"}","{\"metric\":\"pool\"}",null,null,1);
        when(repository.claimNext(3)).thenReturn(claim);
        when(repository.trace(claim.id(),1)).thenReturn(trace);
        when(lookup.find(any(),eq("PoolFull"),eq("pool"))).thenReturn(
                new AlertManualLookup.Evidence("found","env=lab refs=pool@7#0","\nmanual fixture excerpt"));
        var tools=new ToolCallback[0];
        when(chat.getToolCallbacks()).thenReturn(tools);
        when(ai.executeAiOpsAnalysis(eq(model),same(tools),anyString(),any())).thenReturn(Optional.empty());
        var meters=new SimpleMeterRegistry();
        try {
            var snapshots = mock(DatabaseSnapshots.class);
            when(snapshots.evidence(claim.id())).thenReturn("");
            var worker=new AlertAnalysisWorker(mock(org.example.agent.tool.AssetMetricCatalog.class), snapshots,lookup,mock(IncidentService.class),
                    mock(AlertInvestigation.class),Optional.empty(),repository,ai,chat,model,executor,
                    new ObjectMapper(),meters,3);
            worker.dispatchNext();
        } finally { meters.close(); }
        verify(trace).step(eq("managed-manual"),eq("found"),eq(0),anyLong(),eq("env=lab refs=pool@7#0"));
        verify(ai).executeAiOpsAnalysis(eq(model),same(tools),contains("manual fixture excerpt"),any());
    }
}
