package org.example.agent.tool;

import java.net.URI;
import java.time.Instant;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class OfficialDocsSnapshotsTest {
    @TempDir Path directory;

    @Test void comparesSameSourceAcrossRestartsAndDistinguishesLinkChanges() {
        var query=DashScopeDocs.resolve("PostgreSQL","16","锁等待");
        var first=new OfficialDocsSnapshots(directory);
        assertEquals(OfficialDocsSnapshots.Status.FIRST_SEEN,first.observe(query,result("locking","a",1)).status());
        var restarted=new OfficialDocsSnapshots(directory);
        var unchanged=restarted.observe(query,result("locking","a",2));
        assertEquals(OfficialDocsSnapshots.Status.UNCHANGED,unchanged.status());
        assertEquals(Instant.ofEpochSecond(1),unchanged.previousAt());
        assertEquals(OfficialDocsSnapshots.Status.BODY_CHANGED,restarted.observe(query,result("locking","b",3)).status());
        assertEquals(OfficialDocsSnapshots.Status.OUT_OF_ORDER,restarted.observe(query,result("locking","a",2)).status());
        assertEquals(OfficialDocsSnapshots.Status.SOURCE_CHANGED,restarted.observe(query,result("lock-monitoring","c",4)).status());
    }

    @Test void multipleTopicsRequireFullValidationAndCombineAliases() {
        var calls=new AtomicInteger();
        var tool=new OfficialDocsSearchTool(null,new DashScopeDocs("fixture",(request,type,limit)->{
            calls.incrementAndGet();
            return "{\"output\":{\"search_info\":{\"search_results\":[]}}}".getBytes();
        }));
        assertTrue(tool.answer("查官方文档 Java 17 异步任务、traceId=fixture").contains("不在公开词表"));
        assertTrue(tool.answer("查官方文档 Java 17 异步任务、").contains("不在公开词表"));
        assertTrue(tool.answer("查官方文档 Java 17 异步任务、异步任务、异步任务、异步任务").contains("最多"));
        assertEquals(0,calls.get());
        var answer=tool.answer("查官方文档 Java 17 异步任务、CompletableFuture、并发哈希表");
        assertEquals(2,calls.get());
        assertTrue(answer.contains("主题 异步任务"));
        assertTrue(answer.contains("主题 并发哈希表"));
    }

    @Test void readsCompareButFailedFetchNeverUpdatesBaseline() {
        var valid=new java.util.concurrent.atomic.AtomicBoolean(true);
        var tool=new OfficialDocsSearchTool(null,new DashScopeDocs("fixture",(request,type,limit)->{
            if (!valid.get()) throw new java.io.IOException();
            if (request.method().equals("POST")) return "{\"output\":{\"search_info\":{\"search_results\":[]}}}".getBytes();
            return "<main><p>Explicit Locking is described here in detail.</p></main>".getBytes();
        }),new OfficialDocsSnapshots(directory));
        assertEquals(OfficialDocsSnapshots.Status.FIRST_SEEN,tool.search("postgresql","16","锁等待").comparison().status());
        valid.set(false);
        assertNull(tool.search("postgresql","16","锁等待").comparison());
        valid.set(true);
        assertTrue(tool.answer("查官方文档 PostgreSQL 16 锁等待").contains("正文与上次核验一致"));
    }

    private static OfficialDocsSearchTool.Result result(String path,String sha,long when) {
        return new OfficialDocsSearchTool.Result("WEB_VERIFIED","postgresql","16","body",
                URI.create("https://www.postgresql.org/docs/16/"+path+".html"),Instant.ofEpochSecond(when),"title",sha.repeat(64));
    }
}
