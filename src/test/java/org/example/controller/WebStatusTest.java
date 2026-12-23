package org.example.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.agent.tool.PrometheusMetrics.*;
import org.example.asset.AssetApi.ChatAccess;
import org.example.controller.InvestigationScope.*;
import org.example.controller.WebIntentClassifier.Kind;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.http.HttpStatus.FORBIDDEN;

class WebStatusTest {
    private final WebIntentClassifier classifier=new WebIntentClassifier();
    private final String raw="""
            {"kind":"STATUS","target":"NAMED","service":"redis"}
            """;
    private final Instant end=Instant.ofEpochSecond(1000);

    @Test void missingWindowIsDistinctFromOmittedOrInventedExplicitRange() {
        var status=classifier.parse(raw,"检查redis的状态");
        assertEquals(Kind.STATUS,status.kind());
        assertNull(status.minutes());
        assertEquals(Kind.INVESTIGATE,classifier.parse(raw.replace("STATUS","INVESTIGATE"),"看redis抓取状态").kind());
        assertEquals(Kind.DECLINE,classifier.parse(raw,"不要查redis的状态").kind());
        assertEquals(Kind.CLARIFY,classifier.parse(raw,"检查mysql的状态").kind());
        for (var time : List.of("昨天","过去两小时","最近90分钟","过去五分钟","12:20"))
            assertEquals(Kind.CLARIFY,classifier.parse(raw,"检查redis"+time+"的状态").kind());
        var timed=raw.replace("}",",\"minutes\":5,\"timeText\":\"五分钟\"}");
        assertEquals(5,classifier.parse(timed,"检查redis最近五分钟的状态").minutes());
        assertEquals(Kind.CLARIFY,classifier.parse(timed,"检查redis的状态").kind());
    }

    private Result data(double value, int offset) {
        return new Result("OK","",List.of(new Point(1000+offset,value)));
    }

    @Test void missingOrStaleHealthIsNeverReportedAsHealthyOrDown() {
        var ok=data(1,0);
        assertTrue(WebStatus.summary(ok,ok,end).contains("显示容器健康"));
        assertTrue(WebStatus.summary(ok,data(0,0),end).contains("显示容器不健康"));
        for (var missing : List.of(data(1,-30),data(1,-15),data(2,0),new Result("EMPTY","",List.of()))) {
            assertTrue(WebStatus.summary(ok,missing,end).contains("无法判断"));
            assertTrue(WebStatus.summary(missing,ok,end).contains("无法判断"));
        }
        assertTrue(WebStatus.summary(data(0,0),ok,end).contains("无法判断"));
    }

    @Test void namedServiceOverridesFocusWithoutLookingAtEventsAndRequiresAuthorization() {
        var scope=mock(InvestigationScope.class);
        var access=mock(ChatAccess.class);
        var rca=mock(WebEvidence.class);
        var db=mock(JdbcTemplate.class);
        var status=mock(WebStatus.class);
        var service=new WebInvestigation(scope,rca,db,new ObjectMapper().findAndRegisterModules(),status);
        var redis=new Target("cache","redis-01",1,1,1,"redis","redis-01");
        var other=new Target("cache","redis-02",1,1,1,"redis","redis-02");
        var candidates=List.of(redis,other);
        var prior=new WebFocus.Snapshot("old",new WebFocus.Target("dev","app","seckill-01"));
        var choice=classifier.parse(raw,"检查redis的状态");
        when(access.investigationEnvironment(null)).thenReturn("dev");
        when(scope.read(eq(access),eq("dev"),any(),any(),eq(false))).thenReturn(new Snapshot(candidates,List.of()));
        when(scope.named(access,"dev","redis",candidates)).thenReturn(List.of(redis)).thenReturn(candidates);
        when(status.check(eq(access),eq("s"),argThat(task -> task.end().minusSeconds(900).equals(task.start())),
                eq(redis),eq(prior),eq(false))).thenReturn("checked redis");
        assertEquals("checked redis",service.run(access,"s","检查redis的状态",choice,null,null,prior).text());
        var ask=service.run(access,"s","检查redis的状态",choice,null,null,prior).ask();
        assertEquals(WebInvestigation.Field.DEPLOYMENT,ask.field());
        assertEquals(2,ask.options().size());
        when(access.investigationEnvironment(null)).thenThrow(new ResponseStatusException(FORBIDDEN));
        assertTrue(service.run(access,"s","检查redis的状态",choice,null,null,prior).text().contains("权限"));
        verify(status,times(1)).check(any(),any(),any(),any(),any(),anyBoolean());
        verifyNoInteractions(rca);
    }
}
