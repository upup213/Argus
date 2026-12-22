package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import org.example.agent.aiops.AiOpsReportResult;
import org.example.agent.aiops.AiOpsReportValidator;
import org.example.common.RequestEvidence;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/** Report generation only. No tool definitions or tool execution on any fallback. */
@Component
@ConditionalOnProperty(name="alerting.analysis.failover", havingValue="true")
final class AlertReportRouter {
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper mapper;
    private final MeterRegistry meters;
    private final Map<String, Long> cooldown = new ConcurrentHashMap<>();
    private final List<Provider> providers;
    private final long budget;
    private record Provider(String name, URI endpoint, String model, String token) {
        boolean local() { return name.equals("ollama"); }
        @Override public String toString() { return name; }
    }

    AlertReportRouter(ObjectMapper mapper, MeterRegistry meters,
            @Value("${alerting.analysis.primary-url:https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions}") String primary,
            @Value("${alerting.analysis.primary-model:qwen-plus}") String primaryModel,
            @Value("${DASHSCOPE_API_KEY:}") String key,
            @Value("${alerting.analysis.backup-url:}") String backup,
            @Value("${alerting.analysis.backup-model:}") String backupModel,
            @Value("${alerting.analysis.backup-key:}") String backupKey,
            @Value("${alerting.analysis.ollama-url:}") String ollama,
            @Value("${alerting.analysis.ollama-model:qwen2.5:0.5b}") String localModel,
            @Value("${alerting.analysis.budget-seconds:90}") int seconds) {
        this.mapper=mapper;
        this.meters=meters;
        budget=TimeUnit.SECONDS.toNanos(Math.max(3,Math.min(300,seconds)));
        providers=new ArrayList<>();
        add("primary",primary,primaryModel,key);
        add("backup",backup,backupModel,backupKey);
        add("ollama",ollama,localModel,"");
    }

    private void add(String name,String url,String model,String token) {
        if (url.isBlank()) return;
        URI uri=URI.create(url);
        boolean loopback=uri.getHost()!=null && Set.of("localhost","127.0.0.1","[::1]").contains(uri.getHost());
        if (uri.getHost()==null || model.isBlank() || uri.getUserInfo()!=null || uri.getQuery()!=null ||
                !("https".equals(uri.getScheme()) || ("http".equals(uri.getScheme())
                        && (loopback || name.equals("ollama")))))
            throw new IllegalArgumentException("Invalid alert provider settings: "+name);
        providers.add(new Provider(name,uri,model,token));
    }

    AiOpsReportResult report(String prompt, String evidence, AgentTrace trace) throws InterruptedException {
        long deadline=System.nanoTime()+budget;
        String reason="unavailable";
        for (int i=0;i<providers.size();i++) {
            var provider=providers.get(i);
            String name=provider.name();
            long started=System.nanoTime();
            if (i>0) meters.counter("argus.alert.model.switch","to",name).increment();
            if (cooldown.getOrDefault(name,Long.MIN_VALUE)>started) {
                trace.step("provider","cooldown",0,started,name);
                continue;
            }
            long slice=(deadline-started)/(providers.size()-i);
            long end=started+slice;
            for (int attempt=1;attempt<=2;attempt++) {
                long remaining=end-System.nanoTime();
                if (remaining<=0) { reason="budget"; break; }
                try {
                    String input=provider.local()
                            ? "只用以下采样状态和统计写一句中文运维简报。不要推断原因、给出指令或编造数值。\n"+evidence
                            : prompt;
                    var body=Map.of("model",provider.model(),"stream",false,"messages",
                            List.of(Map.of("role","user","content",input)));
                    var request=HttpRequest.newBuilder(provider.endpoint())
                            .timeout(Duration.ofNanos(remaining))
                            .header("Content-Type","application/json")
                            .POST(HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(body)));
                    if (!provider.token().isBlank()) request.header("Authorization","Bearer "+provider.token());
                    RequestEvidence.hit(RequestEvidence.Entry.MODEL);
                    var response=client.send(request.build(),HttpResponse.BodyHandlers.ofByteArray());
                    int code=response.statusCode();
                    if (code==200) {
                        var json=mapper.readTree(response.body());
                        if (json == null) throw new IOException("empty response");
                        String text=(provider.local() ? json.path("message") : json.path("choices").path(0).path("message"))
                                .path("content").asText("").strip();
                        if (provider.local() && !text.isBlank()) {
                            text="# 告警分析报告\n## 活跃告警清单\n参见当前事件及采集记录。\n## 告警根因分析\n"
                                    +"降级分析，根因待确认。\n本地模型简报（未经核实）\n"
                                    +text.substring(0,Math.min(text.length(),800))
                                    +"\n## 结论\n降级分析，根因待确认。";
                        }
                        var result=AiOpsReportValidator.validate(text);
                        if (result.isValid()) {
                            cooldown.remove(name);
                            trace.step("provider","success",attempt,started,name);
                            return result;
                        }
                        reason="invalid_report";
                    } else if (code==401 || code==403) reason="credentials";
                    else if (code==429) reason="rate_limit";
                    else if (code>=500 || code==408) reason="transient";
                    else reason="request";
                } catch (HttpTimeoutException timeout) {
                    reason="timeout";
                } catch (IOException unavailable) {
                    reason="transport";
                }
                trace.step("provider",reason,attempt,started,name);
                meters.counter("argus.alert.model.failure","provider",name,"reason",reason).increment();
                if (provider.local() || !Set.of("transient","transport").contains(reason) || attempt==2) break;
                if (end-System.nanoTime()<TimeUnit.MILLISECONDS.toNanos(300)) break;
                Thread.sleep(200);
            }
            if (!reason.equals("invalid_report") && !reason.equals("request"))
                cooldown.put(name,System.nanoTime()+TimeUnit.SECONDS.toNanos(30));
        }
        throw new Unavailable(reason);
    }

    static final class Unavailable extends RuntimeException {
        Unavailable(String reason) { super("providers_"+reason); }
    }
}
