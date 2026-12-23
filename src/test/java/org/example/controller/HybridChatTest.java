package org.example.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.asset.AssetApi.ChatAccess;
import org.example.controller.HybridTools.*;
import org.example.controller.WebIntentClassifier.*;
import org.junit.jupiter.api.*;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.http.HttpStatus.FORBIDDEN;

class HybridChatTest {
    final ChatAccess actor=mock(ChatAccess.class);
    final HybridTools tools=mock(HybridTools.class);
    final WebInvestigation investigations=mock(WebInvestigation.class);
    final HybridChat agent=new HybridChat(tools,investigations,mock(WebFocus.class));
    final Context ctx=new Context(actor,"s",null,null);
    final HybridState s=new HybridState();
    final Item app=item("app","商城");
    final Item cache=item("cache","缓存");
    final Item queue=item("queue","队列");
    final AtomicInteger index=new AtomicInteger();
    final String topology="""
            {"action":"TOPOLOGY","targets":["app"]}
            """;
    final String done="""
            {"action":"FINAL","sources":[1],"answer":"商城依赖缓存和队列。"}
            """;

    Item item(String id,String name) {
        return new Item(new InvestigationScope.Target(id,id,1,1,1,id,id),name,"host",Set.of());
    }
    ChatModel script(String... steps) {
        return prompt -> new ChatResponse(List.of(new Generation(new AssistantMessage(steps[index.getAndIncrement()]))));
    }
    @BeforeEach void setup() {
        s.intent=new Choice(Kind.COMPOSITE,WebIntentClassifier.Target.NAMED,"商城",null,null,null,null,null);
        s.goal="检查商城依赖是否健康";
        when(actor.readEnvironment(null)).thenReturn("dev");
        when(tools.catalog(ctx,s)).thenReturn(List.of(app,cache,queue));
        when(tools.read(eq(ctx),eq(s),eq(Tool.TOPOLOGY),eq(app),anyList())).thenAnswer(call -> {
            s.discovered.addAll(List.of("cache","queue"));
            return "商城依赖缓存和队列";
        });
    }
    @AfterEach void close() { agent.close(); }

    @Test void choosesParallelStatusAfterDependencyDiscovery() {
        when(tools.health(ctx,s,List.of(cache,queue))).thenReturn(List.of("缓存健康","队列健康"));
        var r=agent.run(script(topology,"""
                {"action":"STATUS","targets":["cache","queue"]}
                ""","""
                {"action":"FINAL","sources":[1,2,3],"answer":"商城依赖的缓存和队列均健康。"}
                """),ctx,s,null,null);
        assertEquals(3,r.report().rounds());
        assertEquals(3,r.report().facts().size());
        assertEquals(3,r.report().tools());
        assertTrue(r.result().text().contains("均健康"));
    }

    @Test void fastPathCanEscalateWithoutRereading() {
        s.intent=new Choice(Kind.ASSET,WebIntentClassifier.Target.NAMED,"商城",null,null,null,null,null);
        var r=agent.run(script(topology,done.replace("[1]","[1,2]")),ctx,s,null,"商城 部署在 host");
        assertEquals(List.of("快速查询","ReAct 探索","模型归纳"),r.report().path());
        assertEquals(2,r.report().tools());
    }

    @Test void repeatedReadStopsWithoutSecondExecution() {
        var r=agent.run(script(topology,topology,topology),ctx,s,null,null);
        assertEquals(1,r.report().tools());
        assertTrue(r.report().path().contains("保留已核实结果"));
        assertFalse(r.result().text().contains("TOPOLOGY"));
        verify(tools,times(1)).read(any(),any(),any(),any(),any());
    }

    @Test void cannotUseHiddenTargetOrUnregisteredTool() {
        var r=agent.run(script("{\"action\":\"STATUS\",\"targets\":[\"cache\"]}"),ctx,s,null,null);
        assertTrue(r.result().text().contains("范围"));
        verify(tools,never()).health(any(),any(),any());
        assertFalse(HybridTools.allowed(Kind.EXPLORE).contains(Tool.STATUS));
        assertFalse(HybridTools.allowed(Kind.ASSET).contains(Tool.RCA));
    }

    @Test void rejectsUntrustedToolFieldsAndUnfoundedClaims() {
        var r=agent.run(script("{\"action\":\"TOPOLOGY\",\"environment\":\"prod\",\"targets\":[\"app\"]}"),ctx,s,null,null);
        assertTrue(r.report().facts().isEmpty());
        var f=List.of(new HybridState.Fact("STATUS","redis","容器检查 61 次"));
        assertFalse(HybridChat.verified(new HybridChat.Action(Tool.FINAL,null,"正常 91 次",List.of(1)),f));
        assertFalse(HybridChat.verified(new HybridChat.Action(Tool.FINAL,null,"HOST_OTHER",List.of(1)),f));
        assertFalse(HybridChat.verified(new HybridChat.Action(Tool.FINAL,null,"已检查",List.of(2)),f));
    }

    @Test void revocationClearsPriorEvidence() {
        doThrow(new ResponseStatusException(FORBIDDEN)).when(actor).requireEnvironmentRead("dev");
        var r=agent.run(script(done),ctx,s,null,"prior evidence");
        assertTrue(r.report().facts().isEmpty());
        assertFalse(r.result().text().contains("prior evidence"));
        assertEquals(0,index.get());
    }

    @Test void pausePersistsBudgetAndNoCredentials() throws Exception {
        s.reserve("ASSET","app");
        s.tokens=499;
        s.rounds=2;
        s.pendingTool="STATUS";
        s.pendingTarget="app";
        s.suspend();
        var now=Instant.now();
        var task=new WebInvestigation.Task(s.id,"dev",s.goal,now.minusSeconds(600),now,now.plusSeconds(900),
                s.remaining(),1,WebInvestigation.Field.STATUS_DEPLOYMENT,List.of(app.target()),List.of(),s);
        var json=new ObjectMapper().findAndRegisterModules();
        var raw=json.writeValueAsString(task);
        assertFalse(raw.contains("started"));
        var saved=json.readValue(raw,WebInvestigation.Task.class).continuation();
        saved.restart();
        assertEquals(499,saved.tokens);
        assertFalse(saved.reserve("ASSET","app"));
        saved.tools=20;
        assertThrows(HybridState.Limit.class,saved::charge);
        saved.tokens=32000;
        assertThrows(HybridState.Limit.class,saved::check);
    }

    @Test void newIntentsStillRejectInvalidScope() {
        var c=new WebIntentClassifier();
        var raw="{\"kind\":\"COMPOSITE\",\"target\":\"NAMED\",\"service\":\"商城\"}";
        assertEquals(Kind.COMPOSITE,c.parse(raw,s.goal).kind());
        assertEquals(Kind.DECLINE,c.parse(raw,"不要检查商城").kind());
        assertEquals(Kind.CLARIFY,c.parse(raw,"检查商城昨天的异常").kind());
        assertEquals(Kind.CLARIFY,c.parse(raw,"检查支付系统").kind());
    }

    @Test void priorReferenceAndMultipleExplicitServicesHaveDistinctScopes() {
        s.intent=new Choice(Kind.STATUS,WebIntentClassifier.Target.PREVIOUS,null,null,null,null,null,null);
        s.goal="它最近怎么样";
        s.discovered.add("cache");
        assertEquals(List.of(cache),HybridChat.visible(s,List.of(app,cache,queue)));
        s.intent=new Choice(Kind.STATUS,WebIntentClassifier.Target.NAMED,"缓存",null,null,null,null,null);
        s.goal="检查缓存和队列的状态";
        assertEquals(List.of(cache,queue),HybridChat.visible(s,List.of(app,cache,queue)));
        var bad=new HybridChat.Action(Tool.FINAL,null,"部署在 dev 主机上",List.of(1));
        assertFalse(HybridChat.verified(bad,List.of(new HybridState.Fact("STATUS","cache","环境 dev"))));
    }

    @Test void summaryRetryCanOnlyAnswerFromPriorToolEvidence() {
        s.intent=new Choice(Kind.EXPLORE,WebIntentClassifier.Target.NAMED,"商城",null,null,null,null,null);
        s.goal="商城有哪些依赖";
        var r=agent.run(script(topology,done.replace("商城","HOST_UNVERIFIED"),"商城依赖缓存和队列。"),ctx,s,null,null);
        assertEquals("商城依赖缓存和队列。",r.result().text());
        assertEquals(List.of(1),r.report().sources());
        assertEquals(1,r.report().tools());
        verifyNoInteractions(investigations);
    }

    @Test void incompleteDependencyChecksCannotPassAsSummary() {
        s.intent=new WebIntentClassifier().parse("""
                {"kind":"COMPOSITE","target":"NAMED","service":"商城","needs":["DEPENDENCY_STATUS"]}
                """,s.goal);
        assertEquals(Set.of(Need.DEPENDENCY_STATUS),s.intent.needs());
        s.downstream.addAll(List.of("cache","queue"));
        when(tools.health(ctx,s,List.of(cache))).thenReturn(List.of("缓存健康"));
        when(tools.health(ctx,s,List.of(queue))).thenReturn(List.of("队列健康"));
        var r=agent.run(script(topology,"""
                {"action":"STATUS","targets":["cache"]}
                """,done,"""
                {"action":"STATUS","targets":["queue"]}
                ""","""
                {"action":"FINAL","sources":[1,2,3],"answer":"缓存和队列均健康。"}
                """),ctx,s,null,null);
        assertEquals(5,r.report().rounds());
        assertEquals(List.of(1,2,3),r.report().sources());
        assertEquals("缓存和队列均健康。",r.result().text());
    }

    @Test void multiAssetLocationAndStatusRequireBothToolsAndAllTargets() {
        s.goal="缓存和队列部署在哪、状态如何";
        s.intent=new Choice(Kind.COMPOSITE,WebIntentClassifier.Target.NAMED,"缓存",null,null,null,null,null,
                Set.of(Need.LOCATION,Need.NAMED_STATUS));
        when(tools.read(eq(ctx),eq(s),eq(Tool.ASSET),any(),anyList())).thenReturn("部署在 host");
        when(tools.health(ctx,s,List.of(cache,queue))).thenReturn(List.of("缓存健康","队列健康"));
        var r=agent.run(script("""
                {"action":"ASSET","targets":["cache","queue"]}
                ""","""
                {"action":"STATUS","targets":[]}
                ""","""
                {"action":"STATUS","targets":["cache","queue"]}
                ""","""
                {"action":"FINAL","sources":[1,2,3],"answer":"都在 host，均健康。"}
                ""","缓存和队列都在 host，均健康。"),ctx,s,null,null);
        assertEquals(List.of(1,2,3,4),r.report().sources());
        assertEquals(4,r.report().tools());
        assertEquals("缓存和队列都在 host，均健康。",r.result().text());
    }

    @Test void fourTargetsStayBoundedAndDuplicateIsNotReadTwice() {
        var db=item("db","数据库");
        when(tools.catalog(ctx,s)).thenReturn(List.of(app,cache,queue,db));
        s.discovered.addAll(List.of("cache","queue","db"));
        when(tools.health(ctx,s,List.of(app,cache,queue))).thenReturn(List.of("正常","正常","正常"));
        when(tools.health(ctx,s,List.of(db))).thenReturn(List.of("正常"));
        var r=agent.run(script("""
                {"action":"STATUS","targets":["app","cache","queue","db","db"]}
                ""","""
                {"action":"FINAL","sources":[1,2,3,4],"answer":"均正常。"}
                """),ctx,s,null,null);
        assertEquals(4,r.report().tools());
        assertEquals(4,r.report().facts().size());
        verify(tools,times(2)).health(any(),any(),anyList());
    }

    @Test void shortAnswersKeepTheBoundaryOfTheCollectedMetrics() {
        s.sources=List.of(1);
        s.facts.add(new HybridState.Fact("STATUS","db","61 个健康检查采样点"));
        assertTrue(HybridChat.scopedAnswer(s,"数据库正常。").contains("容器健康检查"));
        s.facts.set(0,new HybridState.Fact("STATUS","app","仅表示监控可达性"));
        assertTrue(HybridChat.scopedAnswer(s,"抓取成功。").contains("可达性"));
        s.facts.set(0,new HybridState.Fact("ASSET","app","登记实例数 1"));
        assertEquals("部署在 host",HybridChat.scopedAnswer(s,"部署在 host"));
    }

    @Test void deploymentSummariesSeeTheHostWithoutTheSelectorDump() {
        s.intent=new Choice(Kind.ASSET,WebIntentClassifier.Target.NAMED,"商城",null,null,null,null,null);
        s.goal="商城部署在哪";
        var promptText=new java.util.concurrent.atomic.AtomicReference<String>();
        var r=agent.run(prompt -> {
            promptText.set(prompt.getInstructions().get(1).getText());
            return script("""
                    {"action":"FINAL","sources":[1],"answer":"商城部署在 HOST_A，共 1 个实例。"}
                    """).call(prompt);
        },ctx,s,null,"dev / 商城 / app 部署在 HOST_A (host-a)，Prometheus job=app instance=a，Loki 未绑定");
        assertTrue(promptText.get().contains("登记主机名 HOST_A"));
        assertFalse(promptText.get().contains("job=app"));
        assertTrue(r.report().facts().get(0).text().contains("job=app"));
        assertTrue(r.result().text().contains("HOST_A"));
    }

    @Test void unavailablePostInvestigationToolCanOnlyTriggerASummary() {
        s.intent=new Choice(Kind.RCA,WebIntentClassifier.Target.NAMED,"商城",null,null,null,null,null);
        when(investigations.run(eq(actor),eq("s"),eq(s.goal),any(),isNull(),isNull(),isNull(),eq(s)))
                .thenReturn(new WebInvestigation.Result("采集成功，未配置可用日志绑定。",null,s.id,s));
        var r=agent.run(script("""
                {"action":"STATUS","targets":["app"]}
                ""","采集成功。"),ctx,s,null,null);
        assertTrue(r.result().text().contains("缺少日志证据"));
        assertTrue(r.report().path().contains("模型归纳"));
        verify(tools,never()).health(any(),any(),any());
        assertFalse(HybridChat.verified(new HybridChat.Action(Tool.FINAL,null,"无历史经验或依赖异常",List.of(1)),
                r.report().facts()));
    }

    @Test void delegatedRcaSharesTheExistingTaskAndReturnsToTheLoop() {
        when(investigations.run(eq(actor),eq("s"),eq(s.goal),any(),isNull(),isNull(),isNull(),eq(s)))
                .thenReturn(new WebInvestigation.Result("未发现异常",null,s.id,s));
        var answer=agent.run(script("{\"action\":\"RCA\",\"targets\":[\"app\"]}",
                "{\"action\":\"FINAL\",\"answer\":\"未发现异常\",\"sources\":[1]}"),ctx,s,null,null);
        assertEquals(s.id,answer.result().taskId());
        assertTrue(answer.report().path().contains("Supervisor 深度调查"));
        assertEquals("未发现异常",answer.result().text());
    }
}
