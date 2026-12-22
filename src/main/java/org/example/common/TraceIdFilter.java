package org.example.common;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import jakarta.servlet.Filter;

import java.io.IOException;
import java.util.UUID;

@Component
public class TraceIdFilter implements Filter, Ordered {
    private static final Logger log = LoggerFactory.getLogger(TraceIdFilter.class);
    private static final String TRACE_ID_HEADER = "X-Trace-Id";
    @org.springframework.beans.factory.annotation.Value("${argus.observability.request-evidence:false}")
    private boolean evidenceEnabled;

    @Override
    public int getOrder() { return HIGHEST_PRECEDENCE; }

    @Override
    public void doFilter(jakarta.servlet.ServletRequest request, jakarta.servlet.ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        String traceId = req.getHeader(TRACE_ID_HEADER);
        if (traceId == null || !traceId.matches("[a-zA-Z0-9_.:-]{1,80}")) {
            traceId = UUID.randomUUID().toString();
        }
        MDC.put("traceId", traceId);
        resp.setHeader(TRACE_ID_HEADER, traceId);

        try {
            String path = req.getServletPath();
            if (evidenceEnabled && "POST".equals(req.getMethod()) &&
                    java.util.Set.of("/api/chat","/api/chat_stream","/api/ai_ops","/api/ai_ops/investigate").contains(path)) {
                var evidence = new RequestEvidence(traceId,path);
                capture(evidence,req,resp,chain);
            } else chain.doFilter(request, response);
        } finally {
            MDC.remove("traceId");
        }
    }

    private void capture(RequestEvidence evidence, HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws IOException, ServletException {
        var started = new java.util.concurrent.atomic.AtomicBoolean();
        var wrapped = new jakarta.servlet.http.HttpServletRequestWrapper(req) {
            private jakarta.servlet.AsyncContext observe(jakarta.servlet.AsyncContext async) {
                started.set(true);
                async.addListener(new jakarta.servlet.AsyncListener() {
                    public void onComplete(jakarta.servlet.AsyncEvent e) { evidence.finish(resp.getStatus(),"COMPLETE"); }
                    public void onTimeout(jakarta.servlet.AsyncEvent e) { evidence.markAsyncFailure("TIMEOUT"); }
                    public void onError(jakarta.servlet.AsyncEvent e) { evidence.markAsyncFailure("ERROR"); }
                    public void onStartAsync(jakarta.servlet.AsyncEvent e) { e.getAsyncContext().addListener(this); }
                });
                return async;
            }
            @Override public jakarta.servlet.AsyncContext startAsync() { return observe(super.startAsync()); }
            @Override public jakarta.servlet.AsyncContext startAsync(jakarta.servlet.ServletRequest r,
                    jakarta.servlet.ServletResponse s) { return observe(super.startAsync(r,s)); }
        };
        try {
            RequestEvidence.within(evidence,() -> {chain.doFilter(wrapped,resp);return null;});
        } catch (IOException | ServletException | RuntimeException e) {
            evidence.markAsyncFailure("ERROR");
            throw e;
        } catch (Exception e) { throw new ServletException(e); }
        finally {
            if (!started.get()) evidence.finish(resp.getStatus(),"COMPLETE");
        }
    }
}
