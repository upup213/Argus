package org.example.agent.tool;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;

class DashScopeDocsTest {
    private static final String URL="https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/util/concurrent/CompletableFuture.html";

    private static OfficialDocsSearchTool tool(DashScopeDocs.Transport transport) {
        return new OfficialDocsSearchTool(null,new DashScopeDocs("fixture",transport));
    }

    @Test void rejectSensitiveQueriesBeforeTransport() {
        var tool=tool((request,type,size)->fail("Unexpected request"));
        for (String input:List.of("异步任务 10.1.1.1","线程池 traceId=test","线程池\nsecret","token=fixture","线程池 service=internal"))
            assertEquals("NO_MATCH",tool.search("java","17",input).status());
        assertEquals("NO_MATCH",tool.search("java","8","线程池").status());
        assertEquals("NO_MATCH",tool.search("internal","17","线程池").status());
        assertFalse(tool.answer("查官方文档private Java 17 线程池").contains("联网"));
    }

    @Test void rejectSpoofedAndWrongVersion() {
        var query=DashScopeDocs.resolve("java","17","异步任务");
        for (String unsafe:List.of(URL.replace("oracle.com","oracle.com.invalid"),URL.replace("docs.","user@docs."),
                URL.replace("17","18"),URL.replace("java.base",".."),URL.replace("java.base","%2e%2e"),
                URL+"?token=private",URL.replace("https","http"),URL.replace("com/","com:8443/")))
            assertNull(query.official(unsafe),unsafe);
        assertEquals(URL,query.official(URL+"#section").toString());
        assertEquals("Java 17 CompletableFuture API",query.prompt());
    }

    @Test void fetchOnlyValidatedBodyWithoutCredential() {
        var calls=new ArrayList<String>();
        var tool=tool((request,type,size)->{
            calls.add(request.method());
            if (request.method().equals("POST")) {
                assertEquals("dashscope.aliyuncs.com",request.uri().getHost());
                return ("{\"output\":{\"text\":\"private\",\"search_info\":{\"search_results\":["
                        +"{\"url\":\"https://example.invalid/\"},{\"url\":\""+URL+"\"}]}}}").getBytes();
            }
            assertEquals(URL,request.uri().toString());
            assertTrue(request.headers().firstValue("Authorization").isEmpty());
            return "<main><script>private</script><p>CompletableFuture supports asynchronous programming.</p></main>".getBytes();
        });
        var result=tool.search("java","17","异步任务");
        assertEquals("WEB_VERIFIED",result.status());
        assertFalse(result.toString().contains("private"));
        assertEquals(64,result.bodySha256().length());
        assertEquals(List.of("POST","GET"),calls);
    }

    @Test void noSourceAndFailureAreDistinct() {
        var empty=tool((request,type,size)->"{\"output\":{\"search_info\":{\"search_results\":[]}}}".getBytes());
        assertEquals("NO_VERIFIED_SOURCE",empty.search("postgresql","16","锁等待").status());
        assertTrue(empty.answer("查官方文档 PostgreSQL 16 锁等待").contains("本地摘要"));
        var direct=tool((request,type,size)->request.method().equals("POST")
                ? "{\"output\":{\"search_info\":{\"search_results\":[]}}}".getBytes()
                : "<main><p>Explicit Locking is described here in detail.</p></main>".getBytes());
        assertEquals("CATALOGUE_VERIFIED",direct.search("postgresql","16","锁等待").status());
        var down=tool((request,type,size)->{throw new IOException("private");});
        assertEquals("UNAVAILABLE",down.search("java","17","线程池").status());
        assertFalse(down.answer("查官方文档 Java 17 异步任务").contains("private"));
        assertEquals("UNAVAILABLE",new OfficialDocsSearchTool(false,true,"").search("java","17","异步任务").status());
    }

    @Test @EnabledIfEnvironmentVariable(named="ARGUS_DOCS_SEARCH_SMOKE",matches="true")
    void liveSearch() {
        var tool=new OfficialDocsSearchTool(false,true,System.getenv("DASHSCOPE_API_KEY"));
        var hit=tool.search("java","17","异步任务");
        System.out.println("LIVE "+hit);
        assertEquals("WEB_VERIFIED",hit.status());
        assertEquals(URL,hit.url().toString());
        assertTrue(hit.summary().contains("CompletableFuture"));
        assertNotNull(hit.accessedAt());
        assertTrue(hit.summary().length()>80);
        System.out.println("PG "+tool.search("postgresql","16","锁等待"));
    }
}
