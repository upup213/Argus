package org.example.common;

import com.sun.net.httpserver.HttpServer;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.concurrent.*;
import org.example.agent.tool.PrometheusMetrics;
import org.example.agent.tool.LokiLogQueryProvider;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;
import static org.junit.jupiter.api.Assertions.*;

class RequestEvidenceTest {
    @Test void liveProgressIsRequestScopedAndFailureDoesNotInterruptTools() {
        var e = new RequestEvidence("req","/api/chat_stream");
        var updates = new CopyOnWriteArrayList<java.util.List<String>>();
        e.onProgress(updates::add);
        var task = RequestEvidence.invoke(e,()-> RequestEvidence.wrap(()->RequestEvidence.hit(RequestEvidence.Entry.LOKI)));
        CompletableFuture.runAsync(task).join();
        assertEquals(1,updates.size());
        assertTrue(updates.get(0).get(0).startsWith("LOKI@"));
        e.onProgress(steps->{throw new IllegalStateException("disconnected");});
        task.run();
        assertEquals(2,e.count(RequestEvidence.Entry.LOKI));
        assertEquals(1,updates.get(0).size());
        assertNull(RequestEvidence.capture());
    }
    @Test void positiveCallsUseCapturedScopeAcrossThreads() throws Exception {
        var ids = new CopyOnWriteArrayList<String>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/", x -> {
            ids.add(x.getRequestHeaders().getFirst("X-Trace-Id"));
            byte[] payload = "{\"status\":\"success\",\"data\":{\"result\":[]}}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            x.sendResponseHeaders(200,payload.length);
            try (var out=x.getResponseBody()) {out.write(payload);}
        });
        server.start();
        var worker=Executors.newSingleThreadExecutor();
        try {
            String base="http://127.0.0.1:"+server.getAddress().getPort();
            var scope=new RequestEvidence("positive-fixture","/api/chat_stream");
            var other=new RequestEvidence("unrelated","/api/chat");
            var prom = new PrometheusMetrics(new ObjectMapper(),base,"seckill-01");
            var loki = new LokiLogQueryProvider(base,"seckill-01",new ObjectMapper());
            RequestEvidence.within(scope,() -> {
                ChatModel baseModel = prompt -> {
                    assertEquals("positive-fixture",MDC.get("traceId"));
                    return new org.springframework.ai.chat.model.ChatResponse(java.util.List.of());
                };
                var executor=RequestEvidence.observe(RequestEvidence.observe(baseModel, RequestEvidence.Entry.MODEL), RequestEvidence.Entry.EXECUTOR);
                var planner=RequestEvidence.observe(executor, RequestEvidence.Entry.PLANNER);
                var stream=RequestEvidence.observe(new ChatModel() {
                    @Override public org.springframework.ai.chat.model.ChatResponse call(Prompt p) {return baseModel.call(p);}
                    @Override public Flux<org.springframework.ai.chat.model.ChatResponse> stream(Prompt p) {return Flux.just(baseModel.call(p));}
                }, RequestEvidence.Entry.MODEL);
                stream.stream(new Prompt("fixture")).subscribeOn(Schedulers.boundedElastic()).blockLast();
                worker.submit(RequestEvidence.wrap(() -> {
                    planner.call(new Prompt("fixture"));
                    prom.query(PrometheusMetrics.Metric.UP,"seckill-01",null,Instant.now());
                    loki.fetch("seckill-01",Instant.now().minusSeconds(20),Instant.now(),false,1);
                })).get(5,TimeUnit.SECONDS);
                return null;
            });
            assertEquals(java.util.List.of("positive-fixture","positive-fixture"),ids);
            for (var entry:RequestEvidence.Entry.values()) {
                assertEquals(entry==RequestEvidence.Entry.MODEL?2:1,scope.count(entry));
                assertEquals(0,other.count(entry));
            }
            assertNull(worker.submit(RequestEvidence::capture).get());
        } finally {worker.shutdownNow();server.stop(0);}
    }
}
