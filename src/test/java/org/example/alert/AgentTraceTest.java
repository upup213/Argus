package org.example.alert;

import org.example.agent.tool.LokiLogQueryProvider;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.jdbc.core.JdbcTemplate;
import java.time.Instant;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class AgentTraceTest {
    @Test void restoreRequestAndClearWorker() {
        UUID id = UUID.randomUUID();
        var jdbc = mock(JdbcTemplate.class);
        try (var request = MDC.putCloseable("traceId","request1")) {
            try (var trace = new AgentTrace(jdbc,id,1)) {
                assertEquals(id.toString(),MDC.get("traceId"));
            }
            assertEquals("request1",MDC.get("traceId"));
        }
        assertThrows(IllegalStateException.class, () -> {
            try (var trace = new AgentTrace(jdbc,id,2)) {
                assertEquals(id.toString(),MDC.get("traceId"));
                throw new IllegalStateException();
            }
        });
        assertNull(MDC.get("traceId"));
    }

    @Test void categorizeWithoutRecordingModelText() {
        assertEquals("repeated-metric",AlertInvestigation.responseCategory("PENDING"));
        assertEquals("unavailable-action",AlertInvestigation.responseCategory("LOGS"));
        assertEquals("structured",AlertInvestigation.responseCategory("{\"action\":\"STOP\"}"));
        assertEquals("empty",AlertInvestigation.responseCategory(" "));
    }

    @Test void invalidTraceCannotBroadenQuery() {
        var loki = new LokiLogQueryProvider("http://127.0.0.1:1","seckill-01",new com.fasterxml.jackson.databind.ObjectMapper());
        assertEquals("INVALID_TRACE",loki.fetchTrace("seckill-01",Instant.EPOCH,Instant.now(),"bad\"id",false,2).status());
    }
}
