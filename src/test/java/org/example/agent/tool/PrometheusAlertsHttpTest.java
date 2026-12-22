package org.example.agent.tool;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.util.ReflectionTestUtils.setField;

class PrometheusAlertsHttpTest {
    private JsonNode query(int code, String json) throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/alerts", exchange -> {
            try (exchange) {
                byte[] body = json.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(code, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        try {
            var tools = new QueryMetricsTools();
            setField(tools, "prometheusBaseUrl", "http://127.0.0.1:" + server.getAddress().getPort());
            setField(tools, "timeout", 5);
            tools.init();
            return new ObjectMapper().readTree(tools.queryPrometheusAlerts());
        } finally {
            server.stop(0);
        }
    }

    @Test void projectsOnlyAllowedFieldsAndHandlesMissingDescription() throws Exception {
        var result = query(200, """
                {"status":"success","data":{"alerts":[
                  {"labels":{"alertname":"PoolBusy","instance":"app-1","internal":"private"},
                   "annotations":{"description":"queue rising"},"state":"firing","activeAt":"2026-01-01T00:00:00Z"},
                  {"labels":{"alertname":"Timeout","instance":"app-2"},"annotations":{},
                   "state":"pending","activeAt":"invalid"}]}}
                """);
        assertThat(result.get("success").asBoolean()).isTrue();
        assertThat(result.get("alerts").size()).isEqualTo(2);
        assertThat(result.at("/alerts/0/alert_name").asText()).isEqualTo("PoolBusy");
        assertThat(result.at("/alerts/0/instance").asText()).isEqualTo("app-1");
        assertThat(result.at("/alerts/0/description").asText()).isEqualTo("queue rising");
        assertThat(result.at("/alerts/1/description").asText()).isEmpty();
        assertThat(result.at("/alerts/1/duration").asText()).isEqualTo("unknown");
        assertThat(result.toString()).doesNotContain("private");
    }

    @Test void distinguishesEmptyResponseFromApiAndTransportErrors() throws Exception {
        var empty = query(200, "{\"status\":\"success\",\"data\":{\"alerts\":[]}}");
        assertThat(empty.get("success").asBoolean()).isTrue();
        assertThat(empty.get("alerts").size()).isZero();
        var denied = query(200, "{\"status\":\"error\",\"error\":\"denied\"}");
        assertThat(denied.get("success").asBoolean()).isFalse();
        assertThat(denied.get("error").asText()).isEqualTo("denied");
        var unavailable = query(503, "private");
        assertThat(unavailable.get("success").asBoolean()).isFalse();
        assertThat(unavailable.get("error").asText()).contains("503").doesNotContain("private");
    }
}
