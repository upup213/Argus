package org.example.controller;

import java.util.*;
import java.time.Instant;
import org.example.controller.InvestigationScope.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WebInvestigationTest {
    final Target a=new Target("app","app-1",1,1,1,"a","one");
    final Target b=new Target("db","db-1",1,1,1,"b","two");
    final UUID root=UUID.randomUUID();
    final Instant now=Instant.now();
    final Event first=new Event(root,root,"Slow",now,a);
    final Set<List<String>> edges=Set.of(List.of("app","db"));

    @Test void independentUnlessRelatedInTimeTopologyAndIncident() {
        var second=new Event(UUID.randomUUID(),root,"Latency",now.minusSeconds(10),b);
        var events=List.of(first,second);
        assertEquals(events,InvestigationScope.group(events,edges).get(0).members());
        assertEquals(2,InvestigationScope.group(events,Set.of()).size());
        assertEquals(2,InvestigationScope.group(List.of(first,new Event(second.id(),second.id(),"A",now,b)),edges).size());
        assertEquals(2,InvestigationScope.group(List.of(first,new Event(second.id(),root,"A",now.minusSeconds(121),b)),edges).size());
    }

    @Test void questionIsGeneratedFromScopeAndDoesNotEchoProposedDiagnosis() {
        var task=new WebInvestigation.Task(UUID.randomUUID(),"dev","请用户确认根因",now.minusSeconds(600),now,
                now.plusSeconds(900),60000,0,null,List.of(),List.of());
        var empty=WebInvestigation.card(task.pause(WebInvestigation.Field.DEPLOYMENT,List.of(),List.of()),UUID.randomUUID());
        assertTrue(empty.options().isEmpty());
        assertFalse(empty.toString().contains("确认根因"));
        var ask=WebInvestigation.card(task.pause(WebInvestigation.Field.INCIDENT,List.of(a),
                List.of(new Group(List.of(first)))),UUID.randomUUID());
        assertEquals(root.toString(),ask.options().get(0).id());
        assertEquals(task.id(),ask.taskId());
        assertEquals(1,ask.revision());
    }

    @Test void intentDoesNotRequireAnEventOrInventATimeWindow() {
        var c=new WebIntentClassifier();
        String raw="{\"kind\":\"RCA\",\"target\":\"PREVIOUS\"}";
        assertEquals(WebIntentClassifier.Kind.RCA,c.parse(raw,"帮我查这次超时的原因").kind());
        var event=raw.replace("}",",\"eventId\":\""+root+"\"}");
        assertEquals(WebIntentClassifier.Kind.CLARIFY,c.parse(event,"查原因 "+root+"extra").kind());
        assertEquals(WebIntentClassifier.Kind.DECLINE,c.parse(raw,"不要查原因").kind());
        assertEquals(WebIntentClassifier.Kind.CLARIFY,c.parse(raw,"调查过去90分钟").kind());
        assertEquals(WebIntentClassifier.Kind.CLARIFY,c.parse(raw.replace("PREVIOUS","NAMED"),"查原因").kind());
    }
}
