package org.example.agent.tool;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

class PrometheusMetricsTest {
    HttpServer server;
    PrometheusMetrics metrics;
    AtomicReference<String> request = new AtomicReference<>();
    String data;
    Instant end = Instant.ofEpochSecond(1000);

    @BeforeEach void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/", x -> {
            request.set(x.getRequestURI().getQuery());
            byte[] bytes = data.getBytes();
            x.sendResponseHeaders(200, bytes.length);
            x.getResponseBody().write(bytes);
            x.close();
        });
        server.start();
        metrics = new PrometheusMetrics(new ObjectMapper(),"http://127.0.0.1:" + server.getAddress().getPort(),"seckill-01");
    }
    @AfterEach void stop() { server.stop(0); }

    @Test void instant() {
        data = """
                {"status":"success","data":{"resultType":"vector","result":[{"value":[1000,"1"]}]}}
                """;
        var result = metrics.query(PrometheusMetrics.Metric.UP,"seckill-01",null,end);
        assertEquals(1.0,result.samples().get(0).value());
        assertTrue(request.get().contains("instance=\"seckill-01\""));
    }
    @Test void rangeSkipsNaN() {
        data = """
                {"status":"success","data":{"resultType":"matrix","result":[{"values":[[985,"NaN"],[1000,"0.1"]]}]}}
                """;
        var result = metrics.query(PrometheusMetrics.Metric.HTTP_P99_SECONDS,"seckill-01",end.minusSeconds(15),end);
        assertEquals(1,result.samples().size());
        assertTrue(request.get().contains("step=15"));
    }
    @Test void fiveHundredRateIsScoped() {
        data = """
                {"status":"success","data":{"resultType":"matrix","result":[]} }
                """;
        metrics.query(PrometheusMetrics.Metric.HTTP_5XX_RPS,"seckill-01",end.minusSeconds(60),end);
        assertTrue(request.get().contains("sum(rate(http_server_requests_seconds_count{job=\"seckill\",instance=\"seckill-01\",status=~\"5..\"}[1m]))"));
    }
    @Test void empty() {
        data = """
                {"status":"success","data":{"resultType":"matrix","result":[]}}
                """;
        assertEquals("EMPTY",metrics.query(PrometheusMetrics.Metric.PENDING,"seckill-01",end.minusSeconds(900),end).status());
    }
    @Test void restrictScope() {
        assertEquals("INVALID_SCOPE",metrics.query(PrometheusMetrics.Metric.ACTIVE,"other",null,end).status());
        assertEquals("INVALID_SCOPE",metrics.query(PrometheusMetrics.Metric.ACTIVE,"seckill-01",end.minusSeconds(3601),end).status());
        assertNull(request.get());
    }
}
