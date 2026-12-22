package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.example.asset.WorkspacePolicy;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.ai.chat.messages.*;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import java.net.InetSocketAddress;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AlertReliabilityTest {
    @Test void policyChangesNextInvestigationAndReportIndependently() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var paths=new java.util.concurrent.CopyOnWriteArrayList<String>();
        server.createContext("/",exchange -> {
            var path=exchange.getRequestURI().getPath();
            paths.add(path);
            exchange.getRequestBody().readAllBytes();
            String body=path.equals("/local")
                    ? """
                      {"message":{"content":"brief"}}
                      """
                    : """
                      {"choices":[{"message":{"role":"assistant","content":"ok"}}]}
                      """;
            var bytes=body.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200,bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        var registry=new SimpleMeterRegistry();
        try {
            String base="http://127.0.0.1:"+server.getAddress().getPort();
            var router=new AlertReportRouter(new ObjectMapper(),registry,base+"/primary","cloud","secret",
                    base+"/backup","backup","secret2",base+"/local","small",10);
            var policy=mock(WorkspacePolicy.class);
            ReflectionTestUtils.setField(router,"policy",policy);
            var initial=new AlertReportRouter.Choice("","");
            var updated=new AlertReportRouter.Choice("backup","ollama");
            when(policy.current("models","global",AlertReportRouter.Choice.class,initial))
                    .thenReturn(new WorkspacePolicy.Revision<>(0,initial))
                    .thenReturn(new WorkspacePolicy.Revision<>(1,updated));
            var trace=mock(AgentTrace.class);
            for(int i=0;i<2;i++)
                assertEquals("ok",router.new Investigation(System.nanoTime(),trace).call("question"));
            assertTrue(router.report("private","UP OK",trace).isValid());
            assertEquals(List.of("/primary","/backup","/local"),paths);
        } finally { registry.close(); server.stop(0); }
    }

    @Test void protocolPreservesToolContextWithoutInvokingCallbacks() throws Exception {
        var mapper=new ObjectMapper();
        var callback=mock(ToolCallback.class);
        when(callback.getToolDefinition()).thenReturn(ToolDefinition.builder().name("read")
                .description("read").inputSchema("{\"type\":\"object\"}").build());
        var previous=AssistantMessage.builder().content("").toolCalls(List.of(
                new AssistantMessage.ToolCall("a","function","read","{}"))).build();
        var result=ToolResponseMessage.builder().responses(List.of(
                new ToolResponseMessage.ToolResponse("a","read","observed"))).build();
        var protocol=new InvestigationProtocol(mapper,new Prompt(List.of(new SystemMessage("policy"),
                new UserMessage("check"),previous,result),ToolCallingChatOptions.builder().toolCallbacks(callback).build()));
        var body=mapper.valueToTree(protocol.body("backup"));
        assertEquals("a",body.at("/messages/2/tool_calls/0/id").asText());
        assertEquals("a",body.at("/messages/3/tool_call_id").asText());
        assertEquals("observed",body.at("/messages/3/content").asText());
        assertEquals("read",body.at("/tools/0/function/name").asText());
        String reply="""
                {"choices":[{"message":{"tool_calls":[{"id":"b","type":"function",
                "function":{"name":"read","arguments":"{}"}}]}}],"usage":{"prompt_tokens":9,"completion_tokens":3}}
                """;
        var response=protocol.response(mapper.readTree(reply));
        assertEquals("b",response.getResult().getOutput().getToolCalls().get(0).id());
        assertEquals(9,response.getMetadata().getUsage().getPromptTokens());
        assertNull(protocol.response(mapper.readTree(reply.replace("read","write"))));
        verify(callback,never()).call(anyString());
    }

    @Test void correlationRequiresCompleteUnambiguousScope() {
        var webhook=new AlertmanagerWebhookService(null,null,null,"fixture",true);
        var labels=Map.of("service","cart","environment","prod","instance","one","symptom","cache");
        String key=webhook.correlationKey(labels,Map.of(),Map.of("service","cart"));
        assertNotNull(key);
        for (String field:labels.keySet()) {
            var copy=new HashMap<>(labels);
            copy.remove(field);
            assertNull(webhook.correlationKey(copy,Map.of(),null));
            copy.put(field,"other");
            assertNotEquals(key,webhook.correlationKey(copy,Map.of(),null));
        }
        assertNull(webhook.correlationKey(labels,Map.of(),Map.of("instance","two")));
        var conflict=new HashMap<>(labels);
        conflict.put("argus_env","lab");
        assertNull(webhook.correlationKey(conflict,Map.of(),Map.of()));
        assertNotEquals(key,webhook.correlationKey(labels,Map.of("drill","true"),null));
        assertNotEquals(key,webhook.correlationKey(labels,Map.of("businessTraceId","abcdefgh"),null));
    }

    @Test void credentialFailureIsNotRetriedAndLimitedBackupUsesLocalSummaryOnly() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var calls=new AtomicInteger();
        var local=new ArrayList<String>();
        server.createContext("/",exchange -> {
            calls.incrementAndGet();
            String path=exchange.getRequestURI().getPath();
            if (path.equals("/local")) {
                local.add(exchange.getRequestHeaders().getFirst("Authorization")+"|"
                        +new String(exchange.getRequestBody().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));
                var bytes="{\"message\":{\"content\":\"limited\"}}".getBytes();
                exchange.sendResponseHeaders(200,bytes.length);
                exchange.getResponseBody().write(bytes);
            } else exchange.sendResponseHeaders(path.equals("/primary")?401:429,-1);
            exchange.close();
        });
        server.start();
        var registry=new SimpleMeterRegistry();
        try {
            String base="http://127.0.0.1:"+server.getAddress().getPort();
            var router=new AlertReportRouter(new ObjectMapper(),registry,base+"/primary","cloud","secret",
                    base+"/backup","backup","secret2",base+"/local","small",10);
            for (int i=0;i<2;i++)
                assertTrue(router.report("private-event","UP OK",mock(AgentTrace.class)).isValid());
            var session=router.new Investigation(System.nanoTime(),mock(AgentTrace.class));
            assertThrows(AlertReportRouter.Unavailable.class,()->session.call("private-investigation"));
            assertTrue(session.brief("UP OK").contains("降级分析"));
            assertFalse(local.get(2).contains("private-investigation"));
            var expired=router.new Investigation(System.nanoTime()-20_000_000_000L,mock(AgentTrace.class));
            assertThrows(AlertReportRouter.Unavailable.class,()->expired.call("expired"));
            assertThrows(AlertReportRouter.Unavailable.class,()->expired.brief("UP OK"));
            assertEquals(5,calls.get());
            assertEquals(3,local.size());
            assertTrue(local.stream().allMatch(s -> s.startsWith("null|") && s.contains("UP OK")
                    && !s.contains("secret") && !s.contains("private-event")));
        } finally { registry.close(); server.stop(0); }
    }
}
