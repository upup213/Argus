package org.example.common;

import java.util.EnumMap;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicIntegerArray;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

public final class RequestEvidence {
    public enum Entry { MODEL, PLANNER, EXECUTOR, PROMETHEUS, LOKI }
    private static final ThreadLocal<RequestEvidence> CURRENT = new ThreadLocal<>();
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger(RequestEvidence.class);
    private final AtomicIntegerArray counts = new AtomicIntegerArray(Entry.values().length);
    private final AtomicBoolean finished = new AtomicBoolean();
    private final String id, path;
    private volatile String route = "UNCLASSIFIED";
    private volatile String asyncFailure;
    private volatile boolean worker;
    private final java.util.List<String> calls = new java.util.ArrayList<>();
    private final long start = System.nanoTime();

    public synchronized java.util.List<String> calls() { return java.util.List.copyOf(calls); }

    private volatile java.util.function.Consumer<java.util.List<String>> progress;
    public void onProgress(java.util.function.Consumer<java.util.List<String>> observer) { progress=observer; }

    private void record(Entry entry) {
        synchronized(this) {
            if (calls.size() >= 100) return;
            calls.add(entry.name() + "@" + (System.nanoTime()-start)/1_000_000);
        }
        var listener = progress;
        if (listener != null) {
            try { listener.accept(calls()); }
            catch (RuntimeException ignored) { progress=null; }
        }
    }

    RequestEvidence(String id, String path) { this.id=id; this.path=path; }
    public static void alertAttempt(java.util.UUID event, int attempt, Runnable task) {
        var scope = new RequestEvidence("alert-" + event + "-" + attempt, "alert-analysis");
        scope.route = "ALERT";
        try { invoke(scope, () -> {task.run(); return null;}); }
        catch (RuntimeException e) { scope.markAsyncFailure("ERROR"); throw e; }
        finally { scope.finish(0, "RETURNED"); }
    }

    public String requestId() { return id; }
    public static RequestEvidence capture() { return CURRENT.get(); }
    public static void route(String value) { if (capture()!=null) capture().route=value; }
    public static void worker() { if (capture()!=null) capture().worker=true; }
    public static void hit(Entry entry) {
        var scope=capture();
        if (scope!=null) {
            scope.record(entry);
            scope.counts.incrementAndGet(entry.ordinal());
            if (scope.finished.get()) LOG.warn("argus_request_late_call trace_id={} entry={}",scope.id,entry);
        }
    }

    void markAsyncFailure(String why) { asyncFailure=why; }
    int count(Entry entry) { return counts.get(entry.ordinal()); }
    void finish(int status, String outcome) {
        if (!finished.compareAndSet(false,true)) return;
        progress=null;
        var c=new EnumMap<Entry,Integer>(Entry.class);
        for (var e:Entry.values()) c.put(e,counts.get(e.ordinal()));
        LOG.info("argus_request_evidence trace_id={} path={} route={} http_status={} outcome={} async_worker={} model={} planner={} executor={} prometheus={} loki={}",
                id,path,route,status,asyncFailure==null?outcome:asyncFailure,worker,
                c.get(Entry.MODEL),c.get(Entry.PLANNER),c.get(Entry.EXECUTOR),c.get(Entry.PROMETHEUS),c.get(Entry.LOKI));
    }

    public static <T> T within(RequestEvidence scope, Callable<T> task) throws Exception {
        var old=CURRENT.get();
        var priorId=MDC.get("traceId");
        try {
            if (scope==null) CURRENT.remove();
            else { CURRENT.set(scope); MDC.put("traceId",scope.id); }
            return task.call();
        } finally {
            if (old==null) CURRENT.remove(); else CURRENT.set(old);
            if (priorId==null) MDC.remove("traceId"); else MDC.put("traceId",priorId);
        }
    }

    public static <T> T invoke(RequestEvidence scope, java.util.function.Supplier<T> task) {
        try { return within(scope,task::get); }
        catch (RuntimeException e) { throw e; }
        catch (Exception e) { throw new IllegalStateException(e); }
    }

    public static Runnable wrap(Runnable task) {
        var scope=capture();
        var traceId = MDC.get("traceId");
        return () -> invoke(scope, () -> {
            if (scope == null && traceId != null) MDC.put("traceId", traceId);
            task.run();
            return null;
        });
    }

    public static ChatModel observe(ChatModel delegate, Entry entry) {
        var scope=capture();
        if (scope==null) return delegate;
        return new ChatModel() {
            @Override public ChatResponse call(Prompt prompt) {
                return invoke(scope,() -> {hit(entry);return delegate.call(prompt);});
            }
            @Override public Flux<ChatResponse> stream(Prompt prompt) {
                return Flux.defer(() -> invoke(scope,() -> {hit(entry);return delegate.stream(prompt);}));
            }
            @Override public org.springframework.ai.chat.prompt.ChatOptions getDefaultOptions() {
                return delegate.getDefaultOptions();
            }
        };
    }
}
