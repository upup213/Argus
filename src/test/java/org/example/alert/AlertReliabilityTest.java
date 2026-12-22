package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import java.net.InetSocketAddress;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AlertReliabilityTest {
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
            assertEquals(4,calls.get());
            assertEquals(2,local.size());
            assertTrue(local.stream().allMatch(s -> s.startsWith("null|") && s.contains("UP OK")
                    && !s.contains("secret") && !s.contains("private-event")));
        } finally { registry.close(); server.stop(0); }
    }
}
