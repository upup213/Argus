package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.agent.tool.LogQueryProvider;
import org.example.agent.tool.PrometheusMetrics;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AlertInvestigationTest {
    @Test void malformedPlanStillCollectsLogs() throws Exception {
        var model = mock(ChatModel.class);
        when(model.call(anyString())).thenReturn("PENDING", "not-a-tool");
        var metrics = mock(PrometheusMetrics.class);
        var end = Instant.ofEpochSecond(1000);
        when(metrics.query(PrometheusMetrics.Metric.PENDING,"seckill-01",end.minusSeconds(900),end))
                .thenReturn(new PrometheusMetrics.Result("OK","pending",List.of(new PrometheusMetrics.Point(1000,4))));
        LogQueryProvider logs = (instance,start,to,errors,limit) ->
                new LogQueryProvider.Result("UNAVAILABLE",instance,start,to,List.of());
        var evidence = new AlertInvestigation(metrics, Optional.of(logs),new ObjectMapper().findAndRegisterModules())
                .collect("test","seckill-01",end,model);
        assertTrue(evidence.audit().contains("PENDING OK"));
        assertTrue(evidence.audit().contains("LOGS UNAVAILABLE"));
        assertTrue(evidence.audit().contains("fallback:invalid-response"));
        verify(model,times(2)).call(anyString());
    }
}
