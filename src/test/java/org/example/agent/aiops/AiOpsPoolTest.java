package org.example.agent.aiops;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AiOpsPoolTest {
    @Test void alertStartsWithRetrievalAndOffersScopedChecks() {
        var ctx = new AiOpsExecutionContext((a,b,c,d,e)->{}, java.util.Map.of("instance","test","start","t1","end","t2","businessTraceId","trace"));
        ctx.investigateAlert("ExampleRedisLatency","REDIS_SECONDS");
        ctx.enableFollowUp(false);
        ctx.requireLogs(true);
        var first = ctx.retrievalPlan().orElseThrow();
        assertEquals("queryInternalDocs",first.expectedTools().get(0));
        assertEquals("Runbook ExampleRedisLatency REDIS_SECONDS",first.arguments().get("query"));
        assertFalse(ctx.allowedDocs("queryInternalDocs",new com.fasterxml.jackson.databind.ObjectMapper().createObjectNode().put("query","other")));
        ctx.recordStep();
        assertTrue(ctx.retrievalPlan().isEmpty());
        var choices = ctx.followUps();
        assertTrue(choices.stream().anyMatch(p -> p.step().equals("REDIS_SECONDS")));
        assertTrue(choices.stream().noneMatch(p -> p.step().equals("locks")));
        assertTrue(choices.stream().anyMatch(p -> p.expectedTools().contains("queryLogsByTraceId")));
        assertTrue(choices.stream().filter(p -> p.expectedTools().contains("queryMetricRange"))
                .noneMatch(p -> p.arguments().containsKey("businessTraceId")));
    }
    @Test void historyKeepsItsSlotAndRequiresCurrentEvidence() {
        var ctx = new AiOpsExecutionContext((a,b,c,d,e)->{},java.util.Map.of("instance","test","start","t1","end","t2"));
        ctx.investigateAlert("ReplayTimeout","PENDING");
        ctx.enableFollowUp(false);
        ctx.requireLogs(true);
        ctx.bindIncidentRecall(org.mockito.Mockito.mock(org.example.alert.IncidentRecallTool.class));
        var args = new com.fasterxml.jackson.databind.ObjectMapper().createObjectNode();
        String tool = org.example.alert.IncidentRecallTool.NAME;
        ctx.recordStep();
        assertFalse(ctx.allowedRecall(tool,args));
        ctx.recordStep();
        ctx.observe("queryMetricRange","OK","PENDING");
        ctx.selected(new AiOpsPlan("EXECUTE","PENDING",java.util.List.of("queryMetricRange"),java.util.Map.of()));
        assertEquals(java.util.List.of("logs"),ctx.followUps().stream().map(AiOpsPlan::step).toList());
        assertFalse(ctx.followUpInstruction().contains("finish"));
        assertFalse(ctx.followUpInstruction().contains("history"));
        assertTrue(ctx.followUpInstruction().contains("[logs]"));
        ctx.selected(ctx.followUps().get(0));
        ctx.recordStep();
        ctx.observe("queryLogs","OK","fixture");
        ctx.captureExceptionTypes("TimeoutError: synthetic");
        assertTrue(ctx.allowedRecall(tool,args));
        assertTrue(ctx.followUpInstruction().contains("history"));
        assertFalse(ctx.followUpInstruction().contains("finish"));
        assertFalse(ctx.allowedRecall(tool,args.put("eventId","not-allowed")));
        assertTrue(ctx.followUps().stream().anyMatch(p -> p.step().equals("ACTIVE")));
        assertTrue(ctx.followUps().stream().noneMatch(p -> p.step().equals("finish")));
        while (ctx.stepCount() < ctx.budget() - 1) ctx.recordStep();
        assertEquals(java.util.List.of("history"),ctx.followUps().stream().map(AiOpsPlan::step).toList());
        ctx.selected(ctx.followUps().get(0));
        ctx.recordStep();
        assertTrue(ctx.followUps().isEmpty());
    }

    @Test void canStopOrVerifyAfterHistoryWithoutRepeatingIt() {
        var ctx = new AiOpsExecutionContext((a,b,c,d,e)->{},java.util.Map.of("instance","test","start","t1","end","t2"));
        ctx.investigateAlert("ReplayTimeout","PENDING");
        ctx.enableFollowUp(false);
        ctx.requireLogs(true);
        ctx.bindIncidentRecall(org.mockito.Mockito.mock(org.example.alert.IncidentRecallTool.class));
        ctx.recordStep();
        for (String step : java.util.List.of("PENDING", "logs", "history")) {
            var selected = ctx.followUps().stream().filter(p -> p.step().equals(step)).findFirst().orElseThrow();
            ctx.selected(selected);
            ctx.recordStep();
            ctx.observe(selected.expectedTools().get(0), "OK", step);
            if (step.equals("logs")) ctx.captureExceptionTypes("TimeoutError: synthetic");
        }
        var choices = ctx.followUps().stream().map(AiOpsPlan::step).toList();
        assertEquals("finish",choices.get(0));
        assertTrue(choices.contains("ACTIVE"));
        assertFalse(choices.contains("history"));
        assertTrue(ctx.followUpInstruction().contains(choices.toString()));
    }

    @Test void rejectsContinuousClaim() {
        var ctx = new AiOpsExecutionContext((a,b,c,d,e)->{},java.util.Map.of("instance","test"));
        ctx.sampled("PENDING",0);
        ctx.observe("queryMetricRange","OK","PENDING");
        assertFalse(ctx.acceptReport("等待数持续非零"));
        assertTrue(ctx.acceptReport("等待峰值为 38"));
    }
}
