package org.example.agent.tool;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class LokiLogQueryProviderTest {
    private final LokiLogQueryProvider logs = new LokiLogQueryProvider("http://127.0.0.1:1","seckill-01",new ObjectMapper());
    @Test void redactSecrets() {
        assertEquals("user [PHONE] [REDACTED]", LokiLogQueryProvider.redact("user 13800138000 Authorization: Bearer xyz"));
        assertFalse(LokiLogQueryProvider.redact("password=abc").contains("abc"));
    }

    @Test void enforceScope() {
        Instant t = Instant.now();
        assertEquals("INVALID_SCOPE",logs.fetch("other",t,t.plusSeconds(30),false,2).status());
        assertEquals("INVALID_SCOPE",logs.fetch("seckill-01",t,t.plusSeconds(3601),false,2).status());
        assertEquals("INVALID_TIME",new QueryLogsTools(logs).queryLogContext("seckill-01","bad").status());
    }

    @Test void unavailableIsNotEmpty() {
        Instant t = Instant.now();
        assertEquals("UNAVAILABLE",logs.fetch("seckill-01",t,t.plusSeconds(30),false,2).status());
    }
    @Test void windowReplaysBoundaryTimestamp() throws Exception {
        var http = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        http.createContext("/", exchange -> {
            var mapper = new ObjectMapper();
            var pairs = mapper.createArrayNode();
            if (calls.incrementAndGet()==1) {
                for (int i=0;i<999;i++) pairs.addArray().add("200").add("ok");
            }
            pairs.addArray().add("100").add("TimeoutException");
            var root = mapper.createObjectNode().put("status","success");
            var stream = root.putObject("data").putArray("result").addObject();
            stream.putObject("stream").put("instance","lab");
            stream.set("values",pairs);
            byte[] body = mapper.writeValueAsBytes(root);
            exchange.sendResponseHeaders(200,body.length);
            try(var out=exchange.getResponseBody()){out.write(body);}
        });
        http.start();
        try {
            var client = new LokiLogQueryProvider("http://127.0.0.1:"+http.getAddress().getPort(),"lab",new ObjectMapper());
            var result = client.window("lab",Instant.EPOCH,Instant.EPOCH.plusSeconds(1));
            assertEquals(1000,result.entries().size());
            assertEquals(2,result.pages());
            assertFalse(result.truncated());
            assertEquals("TimeoutException",result.entries().get(999).message());
            assertEquals("INVALID_SCOPE",client.fetch("lab",Instant.EPOCH,Instant.EPOCH.plusSeconds(1),false,51).status());
        } finally {http.stop(0);}
    }
}
