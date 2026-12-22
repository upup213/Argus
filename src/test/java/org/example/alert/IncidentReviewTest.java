package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class IncidentReviewTest {
    private static AgentTrace.Step step(int attempt,String stage,String detail) {
        return new AgentTrace.Step(1,Instant.EPOCH,attempt,0,stage,"OK",1,detail);
    }

    private String render(AgentTrace.Step... steps) {
        var event = new AlertEventRepository.AlertEventView(UUID.randomUUID(),"","SeckillPoolWaiting",
                "resolved","",Instant.EPOCH,Instant.EPOCH.plusSeconds(40),"{}","{}",1,Instant.EPOCH,
                Instant.EPOCH,"succeeded",1,"secret",null);
        return IncidentReview.render(event,List.of(steps),"演练",new ObjectMapper());
    }

    private final AgentTrace.Step active=step(1,"executor","queryMetricRange metric=ACTIVE samples=6 min=0 max=30 last=30");
    private final AgentTrace.Step capacity=step(1,"executor","queryMetricRange metric=MAX_POOL samples=6 min=30 max=30 last=30");

    @Test void report() {
        String text=render(active,capacity,step(1,"executor","queryMetricRange metric=PENDING samples=6 min=0 max=34 last=0"),
                step(1,"executor","queryLogs rows=12 HIKARI_TIMEOUT"),step(0,"db-locks","""
                {"status":"OK","database":"secret","capturedAt":"2026-12-17T09:19:56Z",
                "rows":[{"kind":"MDL","object":"seckill_order","count":30,"thread":60,"millis":0}]}
                """));
        for (String token:List.of("40 秒","30/30","峰值 34","获取连接超时","可能原因","候选持锁线程 60","演练"))
            assertTrue(text.contains(token),text);
        assertFalse(text.contains("secret"));
    }

    @Test void noMixedAttemptsOrUnverifiedClaims() {
        String text=render(active,capacity,step(2,"executor","queryLogs rows=1 HIKARI_TIMEOUT secret"),
                step(0,"db-locks","secret"));
        for (String token:List.of("满载","可能原因","获取连接超时","secret"))
            assertFalse(text.contains(token),text);
        assertTrue(text.contains("暂无可用"));
        assertFalse(render(active,capacity).contains("可能原因"));
        assertFalse(render(capacity,step(1,"executor","queryMetricRange metric=ACTIVE samples=6 min=0 max=30 last=20")).contains("满载"));
    }
}
