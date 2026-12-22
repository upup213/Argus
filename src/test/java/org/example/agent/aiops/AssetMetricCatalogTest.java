package org.example.agent.aiops;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.example.agent.tool.*;
import org.example.asset.Assets;
import org.example.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.*;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.core.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AssetMetricCatalogTest {
    final ObjectMapper json = new ObjectMapper();
    final Assets assets = mock(Assets.class);
    final Instant at = Instant.parse("2026-12-22T10:53:57.785Z");
    final String start = at.minusSeconds(900).toString();
    final String config = """
            {"profiles":{"stream":[{"id":"LAG","series":"consumer_lag","description":"消费滞后消息数"}]},
            "bindings":[{"profile":"stream","environment":"lab","service":"queue","deployment":"node",
            "job":"kafka","instance":"k1"}]}
            """;
    final Map<String,String> labels = Map.of("environment","lab","service","queue","job","kafka","instance","k1");

    Map<String, Assets.Version> snapshot() {
        var rows = new HashMap<String,Assets.Version>();
        for (var a : List.of(new Assets.Asset("node",Assets.Kind.DEPLOYMENT,"node",true,null,"host","queue",
                        new Assets.Labels("kafka","k1",null),null),
                new Assets.Asset("host",Assets.Kind.HOST,"host",true,null,null,null,null,null),
                new Assets.Asset("queue",Assets.Kind.SERVICE,"queue",true,null,null,null,null,null)))
            rows.put(a.id(),new Assets.Version(1,at.minusSeconds(3600),a));
        when(assets.list("lab",at)).thenReturn(rows);
        when(assets.list("lab",null)).thenReturn(new HashMap<>(rows));
        return rows;
    }

    AssetMetricCatalog catalog(String source, String url) throws Exception {
        return new AssetMetricCatalog(assets,new PrometheusMetrics(json,url,"seckill-01"),json,
                new ByteArrayResource(source.getBytes(StandardCharsets.UTF_8)));
    }

    @Test void rejectsExpressionsAndChangedOrAmbiguousAssets() throws Exception {
        assertThatThrownBy(() -> catalog(config.replace("consumer_lag","up{} or up"),""))
                .isInstanceOf(IllegalArgumentException.class);
        var rows = snapshot();
        var c = catalog(config,"");
        var bound = c.bind(json.valueToTree(labels),at).orElseThrow();
        for (String k : List.of("instance","job","environment","argus_env","deployment","service")) {
            var invalid = new HashMap<>(labels);
            invalid.put(k,"other");
            assertThat(c.bind(json.valueToTree(invalid),at)).isEmpty();
        }
        assertThat(bound.queryMetricRange("UP","k1",start,at.toString()).status()).isEqualTo("INVALID_SCOPE");
        assertThat(bound.queryMetricRange("LAG","k2",start,at.toString()).status()).isEqualTo("INVALID_SCOPE");
        assertThat(bound.queryMetricRange("LAG","k1","earlier",at.toString()).status()).isEqualTo("INVALID_SCOPE");
        rows.put("duplicate",rows.get("node"));
        assertThat(c.bind(json.valueToTree(labels),at)).isEmpty();
        rows.remove("duplicate");
        when(assets.list("lab",null)).thenReturn(Map.of());
        assertThat(bound.queryMetricRange("LAG","k1",start,at.toString()).status()).isEqualTo("INVALID_SCOPE");
    }

    @Test void newProfileRunsThroughPlannerExecutorAndReportWithoutLegacyTools() throws Exception {
        snapshot();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var requests = new ArrayList<String>();
        server.createContext("/api/v1/query_range", exchange -> {
            requests.add(exchange.getRequestURI().getQuery());
            byte[] data = """
                    {"status":"success","data":{"resultType":"matrix","result":[{"values":[[1797936837,"9"]]}]}}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200,data.length);
            exchange.getResponseBody().write(data);
            exchange.close();
        });
        server.start();
        var meters = new SimpleMeterRegistry();
        try {
            var catalog = catalog(config,"http://127.0.0.1:"+server.getAddress().getPort());
            var context = new AiOpsExecutionContext((a,b,c,d,e)->{},Map.of("instance","k1","start",start,"end",at.toString()));
            context.bindMetrics(catalog.bind(json.valueToTree(labels),at).orElseThrow());
            context.investigateAlert("LagHigh","");
            var runner = new SupervisorAiOpsRunner(mock(ChatService.class),new DateTimeTools(),
                    new InternalDocsTools(mock(RetrievalService.class)),new QueryMetricsTools(),
                    new StaticListableBeanFactory().getBeanProvider(QueryLogsTools.class),meters);
            List<String> prompts = new ArrayList<>();
            ChatModel model = p -> {
                String prompt = p.getInstructions().toString();
                prompts.add(prompt);
                return new ChatResponse(List.of(new Generation(new AssistantMessage(
                        prompt.contains("可选编号=[finish]") ? "finish" : "LAG"))));
            };
            var state = new AiOpsService(runner).executeAiOpsAnalysis(model,new ToolCallback[0],"LagHigh",context).orElseThrow();
            String report = state.value(AiOpsStateKeys.REPORT).orElseThrow().toString();
            assertThat(context.acceptReport(report)).isTrue();
            assertThat(context.acceptReport(report+" extra")).isFalse();
            assertThat(report).contains("metric=LAG","last=9.0");
            assertThat(prompts.get(0)).contains("消费滞后消息数").doesNotContain("HEAP_BYTES");
            assertThat(requests).singleElement().asString().contains("consumer_lag{environment=\"lab\",service=\"queue\",job=\"kafka\",instance=\"k1\"}");
        } finally { meters.close(); server.stop(0); }
    }
}
