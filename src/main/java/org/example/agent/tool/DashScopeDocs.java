package org.example.agent.tool;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.Flow;
import org.example.common.RequestEvidence;
import org.jsoup.Jsoup;

/** Search results supply URLs only. Never trust generated answers or search snippets. */
final class DashScopeDocs {
    private static final URI API = URI.create("https://dashscope.aliyuncs.com/api/v1/services/aigc/text-generation/generation");
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Map<String,String> JAVA = Map.of(
            "线程池","ThreadPoolExecutor","threadpoolexecutor","ThreadPoolExecutor","拒绝策略","ThreadPoolExecutor",
            "httpclient","HttpClient","http客户端","HttpClient","连接超时","HttpClient",
            "异步任务","CompletableFuture","completablefuture","CompletableFuture",
            "并发哈希表","ConcurrentHashMap","concurrenthashmap","ConcurrentHashMap");
    private static final Map<String,String> PG = Map.ofEntries(
            Map.entry("锁","Explicit Locking"),Map.entry("锁等待","Explicit Locking"),
            Map.entry("死锁","Deadlocks"),Map.entry("显式锁","Explicit Locking"),
            Map.entry("deadlock","Deadlocks"),Map.entry("locking","Explicit Locking"),
            Map.entry("pg_locks","pg_locks"),Map.entry("监控","pg_stat_activity"),
            Map.entry("统计","pg_stat_activity"),Map.entry("活动会话","pg_stat_activity"),
            Map.entry("pg_stat_activity","pg_stat_activity"),Map.entry("wait_event","wait_event"),
            Map.entry("锁超时","lock_timeout"),Map.entry("lock_timeout","lock_timeout"),
            Map.entry("超时","statement_timeout"),Map.entry("语句超时","statement_timeout"),
            Map.entry("statement_timeout","statement_timeout"),Map.entry("vacuum","VACUUM"),
            Map.entry("自动清理","autovacuum"),Map.entry("autovacuum","autovacuum"),
            Map.entry("索引","Indexes"),Map.entry("执行计划","EXPLAIN"));
    record Query(String component,String version,String host,String term) {
        String prompt() {
            return component.equals("java") ? "Java 17 "+term+" API" : "PostgreSQL "+version+" "+term;
        }
        URI official(String raw) {
            try {
                URI u=URI.create(raw);
                if (!"https".equals(u.getScheme()) || !host.equals(u.getRawAuthority())
                        || u.getRawQuery()!=null) return null;
                String path=u.getRawPath();
                boolean valid=component.equals("java")
                        ? path.matches("/en/java/javase/17/docs/api/(?:[a-z][a-z0-9.]*/)+"+term+"\\.html")
                        : path.matches("/docs/"+version+"/[a-z0-9_-]+\\.html");
                return valid ? URI.create("https://"+host+path) : null;
            } catch (IllegalArgumentException badUrl) { return null; }
        }
    }

    static Query resolve(String component,String version,String topic) {
        boolean java="java".equalsIgnoreCase(component) && "17".equals(version);
        if (!java && !("postgresql".equalsIgnoreCase(component) && ("16".equals(version)||"17".equals(version))))
            return null;
        String term=(java?JAVA:PG).get(topic);
        if (term==null) return null;
        return java ? new Query("java","17","docs.oracle.com",term)
                : new Query("postgresql",version,"www.postgresql.org",term);
    }

    interface Transport {
        byte[] send(HttpRequest request,String type,int limit) throws IOException,InterruptedException;
    }
    private final String key;
    private final Transport transport;
    DashScopeDocs(String key,Transport transport) { this.key=key; this.transport=transport; }

    static Transport http() {
        var client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER).build();
        return (request,type,limit) -> {
            var future=client.sendAsync(request,info -> new LimitedBody(limit));
            try {
                var response=future.get(request.timeout().orElseThrow().toMillis(),java.util.concurrent.TimeUnit.MILLISECONDS);
                String mime=response.headers().firstValue("Content-Type").orElse("").split(";",2)[0].strip();
                if (response.statusCode()!=200 || !type.equalsIgnoreCase(mime)) throw new IOException("Invalid response");
                return response.body();
            } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
                throw new IOException("Document service unavailable");
            } finally { future.cancel(true); }
        };
    }

    private static final class LimitedBody implements HttpResponse.BodySubscriber<byte[]> {
        private final HttpResponse.BodySubscriber<byte[]> delegate=HttpResponse.BodySubscribers.ofByteArray();
        private Flow.Subscription subscription;
        private long remaining;
        LimitedBody(int limit) { remaining=limit; }
        public java.util.concurrent.CompletionStage<byte[]> getBody() { return delegate.getBody(); }
        public void onSubscribe(Flow.Subscription s) { subscription=s; delegate.onSubscribe(s); }
        public void onNext(List<ByteBuffer> data) {
            for (var buffer:data) {
                remaining-=buffer.remaining();
                if (remaining<0) {
                    subscription.cancel();
                    onError(new IOException("Document too large"));
                    return;
                }
            }
            delegate.onNext(data);
        }
        public void onError(Throwable t) { delegate.onError(t); }
        public void onComplete() { delegate.onComplete(); }
    }

    OfficialDocsSearchTool.Result search(Query query,URI catalogue) throws IOException,InterruptedException {
        if (key==null || key.isBlank()) throw new IOException("Missing key");
        var payload=Map.of("model","qwen-plus",
                "input",Map.of("messages",List.of(Map.of("role","user","content",query.prompt()))),
                "parameters",Map.of("result_format","message","max_tokens",32,"enable_search",true,
                        "search_options",Map.of("forced_search",true,"enable_source",true,
                                "search_strategy","max","assigned_site_list",List.of(query.host()))));
        var request=HttpRequest.newBuilder(API).timeout(Duration.ofSeconds(20))
                .header("Authorization","Bearer "+key).header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(JSON.writeValueAsBytes(payload))).build();
        RequestEvidence.hit(RequestEvidence.Entry.MODEL);
        var results=JSON.readTree(transport.send(request,"application/json",512*1024))
                .at("/output/search_info/search_results");
        if (!results.isArray()) throw new IOException("Missing sources");
        Set<URI> sources=new LinkedHashSet<>();
        for (var item:results) {
            URI candidate=query.official(item.path("url").asText());
            if (candidate!=null) sources.add(candidate);
            if (sources.size()==2) break;
        }
        boolean useCatalogue=catalogue!=null && sources.size()<2 && sources.add(catalogue);
        boolean failed=false;
        for (URI uri:sources) {
            try {
                var get=HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(8)).GET().build();
                var doc=Jsoup.parse(new String(transport.send(get,"text/html",2*1024*1024),StandardCharsets.UTF_8));
                doc.select("script,style,nav,header,footer,form,aside").remove();
                var main=doc.selectFirst("main, .sect1, .chapter, .refentry, .appendix, .sect2");
                if (main!=null) {
                    for (var p:main.select("p, .block, dt")) {
                        String text=p.text();
                        int pos=text.toLowerCase(Locale.ROOT).indexOf(query.term().toLowerCase(Locale.ROOT));
                        if (pos<0) continue;
                        if (text.length()<35 && p.parent()!=null) {
                            text=p.parent().text();
                            pos=text.toLowerCase(Locale.ROOT).indexOf(query.term().toLowerCase(Locale.ROOT));
                        }
                        if (pos<0 || text.length()<35) continue;
                        int start=Math.max(0,pos-150);
                        int end=Math.min(text.length(),pos+300);
                        String excerpt=(start>0 ? "…" : "")+text.substring(start,end)+(end<text.length() ? "…" : "");
                        return new OfficialDocsSearchTool.Result(
                                useCatalogue && uri.equals(catalogue) ? "CATALOGUE_VERIFIED" : "WEB_VERIFIED",query.component(),query.version(),
                                excerpt,uri,Instant.now(),doc.title().substring(0,Math.min(200,doc.title().length())),sha(main.text()));
                    }
                }
            } catch (IOException unavailable) { failed=true; }

        }
        if (failed) throw new IOException("Official page unavailable");
        return null;
    }

    private static String sha(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
