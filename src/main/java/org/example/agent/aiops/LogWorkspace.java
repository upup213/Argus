package org.example.agent.aiops;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.tool.annotation.Tool;
import java.io.IOException;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SocketChannel;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** One event attempt. The artifact capability never leaves the tool boundary. */
public final class LogWorkspace {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final String key;
    private final String socket;
    private volatile boolean stored;
    static final Set<String> OPERATIONS = Set.of("exceptions","timeouts","failures","context");

    LogWorkspace(UUID event, String socket) {
        this.key = event+"_"+UUID.randomUUID();
        this.socket = socket;
    }

    boolean available() { return stored; }

    String store(JsonNode rows) {
        if (socket.isBlank()) return "DISABLED";
        var result = exchange(Map.of("key",key,"op","store","rows",rows));
        stored = "OK".equals(result.path("status").asText());
        return result.path("status").asText("UNAVAILABLE");
    }

    @Tool(description="只读检索本次告警日志。exceptions 统计异常，timeouts 或 failures 返回命中行号")
    public JsonNode inspectLogFile(String operation) {
        if (!stored || !OPERATIONS.contains(operation)) return JSON.createObjectNode().put("status","INVALID_SCOPE");
        return exchange(Map.of("key",key,"op",operation));
    }

    private JsonNode exchange(Map<String,Object> request) {
        try (var channel = SocketChannel.open(UnixDomainSocketAddress.of(socket))) {
            channel.configureBlocking(false);
            var bytes = ByteBuffer.wrap((JSON.writeValueAsString(request)+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
            if (bytes.remaining()>4194304) throw new IOException();
            var reply = ByteBuffer.allocate(2048);
            long deadline = System.nanoTime()+TimeUnit.SECONDS.toNanos(2);
            while (System.nanoTime()<deadline) {
                if (bytes.hasRemaining()) channel.write(bytes);
                else if (channel.read(reply)<0 || !reply.hasRemaining() ||
                        reply.position()>0 && reply.get(reply.position()-1)=='\n') {
                    var result = JSON.readTree(reply.array(),0,reply.position());
                    if (result==null || !result.isObject()) throw new IOException();
                    return result;
                }
                Thread.sleep(5);
            }
            return JSON.createObjectNode().put("status","TIMEOUT");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException unavailable) {
            // A missing worker must never cause raw log content to be returned.
        }
        return JSON.createObjectNode().put("status","UNAVAILABLE");
    }
}
