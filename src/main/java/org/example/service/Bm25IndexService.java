package org.example.service;

import com.google.gson.JsonObject;
import org.example.dto.DocumentChunk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * BM25 关键词召回服务。
 *
 * 分片来源：直接对语料目录用同一个 {@link DocumentChunkService} 生成，
 * 因此 ref（文件名#chunkIndex）与偏移（startIndex/endIndex）和向量库中的分片一致，便于 RRF 按 ref 对齐。
 *
 * 说明：索引懒加载（首次检索时建），构建后只读、可并发查询。
 * 当前按“配置目录内的文件”构建；生产可改为从向量库全量加载（避免与入库来源不一致）。
 */
@Service
public class Bm25IndexService {

    private static final Logger logger = LoggerFactory.getLogger(Bm25IndexService.class);

    @Autowired
    private DocumentChunkService chunkService;

    @Value("${rag.retrieval.bm25.dir:deploy/runbooks}")
    private String docsDir;

    private volatile Bm25Index index;

    /** 懒加载：首次使用时构建倒排索引。 */
    public void ensureBuilt() {
        if (index != null) {
            return;
        }
        synchronized (this) {
            if (index == null) {
                long t0 = System.currentTimeMillis();
                index = build(docsDir);
                logger.info("BM25 索引构建完成: 文档 {} 条, 目录 {}, 耗时 {} ms",
                        index.size(), docsDir, System.currentTimeMillis() - t0);
            }
        }
    }

    public int size() {
        ensureBuilt();
        return index.size();
    }

    /** 从指定目录构建索引（测试或更换语料时可显式调用）。 */
    public Bm25Index build(String dir) {
        Path root = Paths.get(dir).normalize();
        List<Path> files;
        try (Stream<Path> stream = Files.walk(root)) {
            files = stream
                    .filter(Files::isRegularFile)
                    .filter(p -> {
                        String name = p.getFileName().toString();
                        return name.endsWith(".txt") || name.endsWith(".md");
                    })
                    .sorted(Comparator.comparing(Path::toString))
                    .toList();
        } catch (Exception e) {
            throw new RuntimeException("扫描 BM25 语料目录失败: " + dir, e);
        }

        List<Bm25Index.DocInput> inputs = new ArrayList<>();
        for (Path file : files) {
            try {
                String content = Files.readString(file, StandardCharsets.UTF_8);
                String fileName = file.getFileName().toString();
                List<DocumentChunk> chunks = chunkService.chunkDocument(content, file.toString());
                for (DocumentChunk chunk : chunks) {
                    JsonObject meta = new JsonObject();
                    meta.addProperty("_file_name", fileName);
                    meta.addProperty("chunkIndex", chunk.getChunkIndex());
                    meta.addProperty("startIndex", chunk.getStartIndex());
                    meta.addProperty("endIndex", chunk.getEndIndex());
                    String ref = fileName + "#" + chunk.getChunkIndex();
                    inputs.add(new Bm25Index.DocInput(ref, chunk.getContent(), meta.toString()));
                }
            } catch (Exception e) {
                logger.warn("BM25 跳过文件（读取/切分失败）: {}, {}", file, e.getMessage());
            }
        }
        return new Bm25Index(inputs);
    }

    /**
     * 关键词检索 topN，映射为统一的 SearchResult（keywordScore 为 BM25 分，score 置 0）。
     */
    public List<VectorSearchService.SearchResult> searchTopN(String query, int topN) {
        ensureBuilt();
        List<Bm25Index.SearchHit> hits = index.search(query, topN);
        List<VectorSearchService.SearchResult> out = new ArrayList<>(hits.size());
        for (Bm25Index.SearchHit hit : hits) {
            Bm25Index.DocInput doc = index.doc(hit.docId);
            VectorSearchService.SearchResult r = new VectorSearchService.SearchResult();
            r.setRef(doc.ref);
            r.setContent(doc.content);
            r.setMetadata(doc.metadata);
            r.setKeywordScore((float) hit.score);
            out.add(r);
        }
        return out;
    }
}
