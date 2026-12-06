package org.example.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class Bm25IndexTest {

    private static Bm25Index sampleIndex() {
        return new Bm25Index(List.of(
                new Bm25Index.DocInput("disk_high_usage.md#0",
                        "磁盘 inode 耗尽时，即使 df 有空间也会报 no space left on device", "{}"),
                new Bm25Index.DocInput("cpu_high_usage.md#0",
                        "CPU 使用率过高，先看 top 找出占用最高的进程", "{}"),
                new Bm25Index.DocInput("redis-key-eviction.md#0",
                        "redis 内存不足时按 maxmemory-policy 淘汰键", "{}")));
    }

    @Test
    void search_inodeHitsDiskDoc() {
        Bm25Index index = sampleIndex();
        List<Bm25Index.SearchHit> hits = index.search("inode 耗尽", 3);
        assertThat(hits).isNotEmpty();
        assertThat(index.doc(hits.get(0).docId).ref).isEqualTo("disk_high_usage.md#0");
    }

    @Test
    void search_redisHitsEvictionDoc() {
        Bm25Index index = sampleIndex();
        List<Bm25Index.SearchHit> hits = index.search("redis 内存 淘汰", 3);
        assertThat(hits).isNotEmpty();
        assertThat(index.doc(hits.get(0).docId).ref).isEqualTo("redis-key-eviction.md#0");
    }

    @Test
    void search_isDeterministic() {
        Bm25Index index = sampleIndex();
        List<Bm25Index.SearchHit> a = index.search("inode 磁盘", 3);
        List<Bm25Index.SearchHit> b = index.search("inode 磁盘", 3);
        assertThat(a).extracting(h -> h.docId).containsExactlyElementsOf(
                b.stream().map(h -> h.docId).toList());
    }

    @Test
    void search_unrelatedQueryReturnsEmpty() {
        assertThat(sampleIndex().search("Kubernetes StatefulSet", 3)).isEmpty();
    }
}
