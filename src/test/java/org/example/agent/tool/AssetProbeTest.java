package org.example.agent.tool;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.example.asset.Assets;
import org.junit.jupiter.api.*;
import org.springframework.core.io.ClassPathResource;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AssetProbeTest {
    final ObjectMapper json = new ObjectMapper();
    final Assets assets = mock(Assets.class);
    final PrometheusMetrics prom = mock(PrometheusMetrics.class);
    final LogQueryProvider logs = mock(LogQueryProvider.class);
    final Instant at = Instant.parse("2026-12-22T10:53:57Z");
    final String env = "verified-51";
    final Map<String,Assets.Version> rows = new HashMap<>();
    final Map<String,String> labels = Map.of("environment",env,"service","svc-real-seckill","job","seckill","instance","seckill-01");
    AssetMetricCatalog catalog;

    void add(Assets.Asset a) {
        rows.put(a.id(),new Assets.Version(1,at.minusSeconds(800),a));
    }

    @BeforeEach void setup() throws Exception {
        catalog = new AssetMetricCatalog(assets,prom,json,new ClassPathResource("metric-catalog.json"));
        add(new Assets.Asset("host",Assets.Kind.HOST,"host",true,null,null,null,null,null));
        for (String job : List.of("seckill","redis","mysql")) {
            String service = "svc-real-"+job;
            add(new Assets.Asset(service,Assets.Kind.SERVICE,job,true,null,null,null,null,null));
            add(new Assets.Asset("deployment-"+job+"-01",Assets.Kind.DEPLOYMENT,job,true,null,"host",service,
                    new Assets.Labels(job,job+"-01",null),new Assets.Labels(job,job+"-01",job+"-app")));
        }
        add(new Assets.Asset("edge",Assets.Kind.DEPENDENCY,"edge",true,null,null,"svc-real-seckill",
                null,null,"svc-real-redis"));
        when(assets.list(env,at)).thenReturn(new HashMap<>(rows));
        when(assets.list(env,null)).thenReturn(rows);
    }

    AssetProbe probe() {
        return catalog.probe(json.valueToTree(labels),at,Optional.of(logs)).orElseThrow();
    }

    @Test void directOnlyWithBudgetAndNoRawLogText() {
        var p = probe();
        assertThat(p.choices()).containsOnlyKeys("logs","dep1_COLLECTED","dep1_HEALTHY","dep1_BLOCKED_CLIENTS");
        when(logs.assetErrors("","seckill","seckill-01","seckill-app",at.minusSeconds(800),at))
                .thenReturn(new LogQueryProvider.Result("OK","seckill-01",at.minusSeconds(800),at,
                        List.of(new LogQueryProvider.Entry(at.minusSeconds(1),"timeout sensitive"))));
        assertThat(p.queryAssetEvidence("logs").summary()).contains("超时样本=1").doesNotContain("sensitive");
        when(prom.fetch(any(),eq(at.minusSeconds(800)),eq(at))).thenReturn(
                new PrometheusMetrics.Result("OK","",List.of(new PrometheusMetrics.Point(at.getEpochSecond(),0))));
        assertThat(p.queryAssetEvidence("dep1_COLLECTED").summary()).contains("svc-real-redis","last=0.0");
        assertThat(p.queryAssetEvidence("dep1_HEALTHY").status()).isEqualTo("OK");
        for (String op : List.of("dep1_COLLECTED","dep1_BLOCKED_CLIENTS","dep2_COLLECTED","dep1_USED_MEMORY"))
            assertThat(p.queryAssetEvidence(op).status()).isEqualTo("INVALID_SCOPE");
        verify(prom,times(2)).fetch(contains("environment=\"verified-51\",service=\"svc-real-redis\",job=\"redis\",instance=\"redis-01\""),any(),any());
    }

    @Test void revocationAmbiguityAndConflictsFailClosed() {
        var p = probe();
        var original = rows.remove("edge");
        assertThat(p.queryAssetEvidence("dep1_COLLECTED").status()).isEqualTo("INVALID_SCOPE");
        assertThat(probe().choices()).containsOnlyKeys("logs");
        rows.put("edge",original);
        rows.put("replica",rows.get("deployment-redis-01"));
        assertThat(probe().choices()).containsOnlyKeys("logs");
        rows.remove("replica");
        rows.remove("host");
        assertThat(p.queryAssetEvidence("logs").status()).isEqualTo("INVALID_SCOPE");
        for (String key : List.of("env","argus_env","environment","service","deployment","instance")) {
            var conflict = new HashMap<>(labels);
            conflict.put(key,"other");
            assertThat(catalog.probe(json.valueToTree(conflict),at,Optional.of(logs))).isEmpty();
        }
        verifyNoInteractions(prom,logs);
    }

    @Test void scopedLokiRejectsMixedStreamsAndHandlesEmpty() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var requests = new ArrayList<String>();
        server.createContext("/loki/api/v1/query_range",e -> {
            requests.add(e.getRequestURI().getQuery());
            String stream = """
                    {"stream":{"environment":"other","instance":"i","service_name":"svc","job":"app"},"values":[]}
                    """;
            var response = ("{\"status\":\"success\",\"data\":{\"result\":["+(requests.size()==1 ? stream : "")+"]}}")
                    .getBytes(StandardCharsets.UTF_8);
            e.sendResponseHeaders(200,response.length);
            e.getResponseBody().write(response);
            e.close();
        });
        server.start();
        try {
            var client = new LokiLogQueryProvider("http://127.0.0.1:"+server.getAddress().getPort(),"",json);
            for (String expected : List.of("UNAVAILABLE","EMPTY"))
                assertThat(client.assetErrors("lab","app","i","svc",at.minusSeconds(20),at).status()).isEqualTo(expected);
            assertThat(requests.get(0)).contains("environment=\"lab\"","job=\"app\"","instance=\"i\"","service_name=\"svc\"");
        } finally { server.stop(0); }
    }
}
