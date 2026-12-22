package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import org.example.agent.aiops.AiOpsReportResult;
import org.example.agent.aiops.AiOpsReportValidator;
import org.example.common.RequestEvidence;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/** Cloud agent turns and report generation share provider cooldowns. Local inference is report-only. */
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

    @org.springframework.beans.factory.annotation.Autowired(required=false)
    private org.example.asset.WorkspacePolicy policy;

    record Choice(String cloud, String report) {}
    private List<Provider> ordered(boolean report) {
        if(policy==null)return providers;
        var choice=policy.current("models","global",Choice.class,new Choice("","")).value();
        String preferred=report?choice.report():choice.cloud();
        return providers.stream().sorted(Comparator.comparing(p->!p.name().equals(preferred))).toList();
    }
    Map<String,Object> settings() {
        return Map.of("providers",providers.stream().map(p->Map.of("name",p.name(),"model",p.model(),"local",p.local())).toList(),
                "policy",policy.current("models","global",Choice.class,new Choice("","")));
    }
    void configure(String actor,org.example.asset.WorkspacePolicy.Revision<Choice> update) {
        Choice c=update.value();
        if(c==null || c.cloud()==null || c.report()==null ||
                (!c.cloud().isEmpty() && providers.stream().noneMatch(p->!p.local()&&p.name().equals(c.cloud()))) ||
                (!c.report().isEmpty() && providers.stream().noneMatch(p->p.name().equals(c.report()))))
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST);
        policy.save("models","global",actor,update.revision(),c);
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
        return reports(ordered(true),System.nanoTime()+budget,trace,prompt,evidence);
    }

    private AiOpsReportResult reports(List<Provider> chain,long deadline,AgentTrace trace,String prompt,String evidence)
            throws InterruptedException {
        return route(chain,deadline,trace,new Turn<AiOpsReportResult>() {
            public Object body(Provider provider) {
                RequestEvidence.hit(RequestEvidence.Entry.MODEL);
                if (provider.local()) return localBody(provider,evidence);
                return Map.of("model",provider.model(),"stream",false,"messages",
                        List.of(Map.of("role","user","content",prompt)));
            }
            public AiOpsReportResult parse(Provider provider,JsonNode json) {
                return parseReport(json,provider.local());
            }
        });
    }

    private interface Turn<T> {
        Object body(Provider provider);
        T parse(Provider provider,JsonNode json) throws IOException;
    }

    final class Investigation implements ChatModel {
        private final AgentTrace trace;
        private final long deadline;
        private final List<Provider> cloud=ordered(false).stream().filter(p -> !p.local()).toList();
        private final List<Provider> local=providers.stream().filter(Provider::local).toList();
        private volatile Unavailable failure;

        Investigation(long started,AgentTrace trace) {
            this.trace=trace;
            deadline=started+Math.min(budget,TimeUnit.SECONDS.toNanos(60));
        }

        long remainingMillis() {
            return Math.max(0,TimeUnit.NANOSECONDS.toMillis(deadline-System.nanoTime()));
        }

        public ChatResponse call(Prompt prompt) {
            if (failure!=null) throw failure;
            var protocol=new InvestigationProtocol(mapper,prompt);
            try {
                long reserve=local.isEmpty()?0:Math.max(0,(deadline-System.nanoTime())/4);
                return route(cloud,deadline-reserve,trace,new Turn<ChatResponse>() {
                    public Object body(Provider p) { return protocol.body(p.model()); }
                    public ChatResponse parse(Provider p,JsonNode json) throws IOException { return protocol.response(json); }
                });
            } catch (Unavailable e) {
                failure=e;
                throw e;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("investigation interrupted",e);
            }
        }

        boolean exhausted() { return failure!=null; }

        String brief(String evidence) throws InterruptedException {
            if (!exhausted()) throw new IllegalStateException("Cloud still available");
            if (local.isEmpty()) throw failure;
            meters.counter("argus.alert.model.switch","to","ollama").increment();
            return route(local,deadline,trace,new Turn<String>() {
                public Object body(Provider provider) {
                    RequestEvidence.hit(RequestEvidence.Entry.MODEL);
                    return localBody(provider,evidence);
                }
                public String parse(Provider provider,JsonNode json) { return localSummary(json); }
            });
        }
    }

    private <T> T route(List<Provider> chain,long deadline,AgentTrace trace,Turn<T> turn) throws InterruptedException {
        String reason="unavailable";
        for (int i=0;i<chain.size();i++) {
            var provider=chain.get(i);
            String name=provider.name();
            long started=System.nanoTime();
            if (i>0) meters.counter("argus.alert.model.switch","to",name).increment();
            if (cooldown.getOrDefault(name,Long.MIN_VALUE)>started) {
                trace.step("provider","cooldown",0,started,name);
                continue;
            }
            if (started>=deadline) throw new Unavailable("budget");
            long slice=(deadline-started)/(chain.size()-i);
            long end=started+slice;
            for (int attempt=1;attempt<=2;attempt++) {
                long remaining=end-System.nanoTime();
                if (remaining<=0) { reason="budget"; break; }
                try {
                    var body=turn.body(provider);
                    var request=HttpRequest.newBuilder(provider.endpoint())
                            .timeout(Duration.ofNanos(remaining))
                            .header("Content-Type","application/json")
                            .POST(HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(body)));
                    if (!provider.token().isBlank()) request.header("Authorization","Bearer "+provider.token());
                    var response=client.send(request.build(),HttpResponse.BodyHandlers.ofByteArray());
                    int code=response.statusCode();
                    if (code==200) {
                        var json=mapper.readTree(response.body());
                        if (json == null) throw new IOException("empty response");
                        T result=turn.parse(provider,json);
                        if (result!=null) {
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
            if (!Set.of("invalid_report","request","budget").contains(reason))
                cooldown.put(name,System.nanoTime()+TimeUnit.SECONDS.toNanos(30));
        }
        throw new Unavailable(reason);
    }

    private Object localBody(Provider provider,String evidence) {
        String input="只用以下采样状态和统计写一句中文运维简报。不要推断原因、给出指令或编造数值。\n"+evidence;
        return Map.of("model",provider.model(),"stream",false,"messages",List.of(Map.of("role","user","content",input)));
    }

    private String localSummary(JsonNode json) {
        String text=json.path("message").path("content").asText("").strip();
        if (text.isEmpty()) return null;
        return "降级分析，根因待确认。\n本地模型简报（未经核实）\n"
                +text.substring(0,Math.min(text.length(),800)).replaceAll("\\R+"," ");
    }

    private AiOpsReportResult parseReport(JsonNode json,boolean local) {
        String text;
        if (local) {
            String summary=localSummary(json);
            if (summary==null) return null;
            text="# 告警分析报告\n## 活跃告警清单\n参见当前事件及采集记录。\n## 告警根因分析\n"
                    +summary+"\n## 结论\n降级分析，根因待确认。";
        } else text=json.path("choices").path(0).path("message").path("content").asText("").strip();
        var report=AiOpsReportValidator.validate(text);
        return report.isValid()?report:null;
    }

    static final class Unavailable extends RuntimeException {
        Unavailable(String reason) { super("providers_"+reason); }
    }
}
