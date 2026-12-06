package org.example.service;

import org.example.common.BizException;
import org.example.common.ErrorCode;
import org.example.service.VectorSearchService.SearchResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 检索门面：按配置选择检索路径，统一返回 {@link SearchResult}。
 *
 * 当前实现：
 *   - vector：纯向量检索（默认，行为与改造前完全一致）；
 *   - hybrid / hybrid+rerank：尚未实现，显式报错，避免“开了配置却悄悄回退”导致评测结果失真。
 *
 * 设计目的（P1 阶段 0）：让检索模式成为配置项，改造前后可一键切换、可对比、可回滚。
 */
@Service
public class RetrievalService {

    private static final Logger logger = LoggerFactory.getLogger(RetrievalService.class);

    public static final String MODE_VECTOR = "vector";
    public static final String MODE_BM25 = "bm25";
    public static final String MODE_HYBRID = "hybrid";
    public static final String MODE_HYBRID_RERANK = "hybrid+rerank";

    @Autowired
    private VectorSearchService vectorSearchService;

    @Autowired
    private Bm25IndexService bm25IndexService;

    @Autowired
    private RerankService rerankService;

    @Value("${rag.retrieval.mode:vector}")
    private String defaultMode;

    @Value("${rag.retrieval.candidate-k:20}")
    private int candidateK;

    /** RRF 常数（可配置）：score = Σ 1/(k + rank) */
    @Value("${rag.retrieval.rrf-k:60}")
    private double rrfK;

    /** 两路融合权重（默认等权） */
    @Value("${rag.retrieval.vector-weight:1.0}")
    private double vectorWeight;

    @Value("${rag.retrieval.bm25-weight:1.0}")
    private double bm25Weight;

    /** 按全局配置的默认模式检索。 */
    public List<SearchResult> retrieve(String query, int topK) {
        return retrieve(query, topK, defaultMode);
    }

    /**
     * 按指定模式检索（用于评测对比；null/空则用默认模式）。
     */
    public List<SearchResult> retrieve(String query, int topK, String mode) {
        String m = (mode == null || mode.isBlank()) ? defaultMode : mode.trim().toLowerCase();
        switch (m) {
            case MODE_VECTOR:
                return vectorSearchService.searchSimilarDocuments(query, topK);
            case MODE_BM25:
                return bm25IndexService.searchTopN(query, topK);
            case MODE_HYBRID:
                return hybrid(query, topK);
            case MODE_HYBRID_RERANK:
                return hybridRerank(query, topK);
            default:
                throw new BizException(ErrorCode.BAD_REQUEST, "未知检索模式: " + m);
        }
    }

    /**
     * 混合检索：向量 top-cand 与 BM25 top-cand 用 RRF 融合，取 topK。
     * 对齐键优先用 `ref`（source#chunkIndex），缺失时退化为内容位置，避免依赖 Milvus 主键。
     */
    private List<SearchResult> hybrid(String query, int topK) {
        int candK = candidateK > 0 ? candidateK : 20;
        int vectorCand = Math.max(topK, Math.min(candK, 100)); // 向量接口 topK 上限 100
        List<SearchResult> vectorHits = vectorSearchService.searchSimilarDocuments(query, vectorCand);
        List<SearchResult> bm25Hits = bm25IndexService.searchTopN(query, candK);
        return rrfFuse(vectorHits, bm25Hits, topK);
    }

    private static class Fused {
        SearchResult base;
        double rrf;
    }

    private static String keyOf(SearchResult r, int idx, String prefix) {
        return r.getRef() != null && !r.getRef().isBlank() ? r.getRef() : prefix + "#" + idx;
    }

    private List<SearchResult> rrfFuse(List<SearchResult> vectorHits, List<SearchResult> bm25Hits, int topK) {
        double k = rrfK > 0 ? rrfK : 60.0;
        double wv = vectorWeight > 0 ? vectorWeight : 1.0;
        double wb = bm25Weight > 0 ? bm25Weight : 1.0;
        Map<String, Fused> fused = new LinkedHashMap<>();
        for (int i = 0; i < vectorHits.size(); i++) {
            SearchResult r = vectorHits.get(i);
            Fused f = fused.computeIfAbsent(keyOf(r, i, "v"), key -> new Fused());
            if (f.base == null) {
                f.base = r;
            }
            f.rrf += wv / (k + i + 1);
        }
        for (int i = 0; i < bm25Hits.size(); i++) {
            SearchResult r = bm25Hits.get(i);
            Fused f = fused.computeIfAbsent(keyOf(r, i, "b"), key -> new Fused());
            if (f.base == null) {
                f.base = r; // 仅 BM25 命中的分片
            } else {
                f.base.setKeywordScore(r.getKeywordScore());
            }
            f.rrf += wb / (k + i + 1);
        }

        List<Fused> ordered = new ArrayList<>(fused.values());
        ordered.sort(Comparator.comparingDouble((Fused f) -> f.rrf).reversed());
        List<SearchResult> out = new ArrayList<>(Math.min(topK, ordered.size()));
        for (int i = 0; i < ordered.size() && i < topK; i++) {
            Fused f = ordered.get(i);
            f.base.setFusionScore((float) f.rrf);
            out.add(f.base);
        }
        return out;
    }

    /**
     * 混合 + 重排：先 RRF 融合出 candidateK 个候选，再调重排精排到 topK。
     * 重排失败/超时降级为 RRF 顺序，不阻断检索。
     */
    private List<SearchResult> hybridRerank(String query, int topK) {
        int candK = candidateK > 0 ? candidateK : 20;
        List<SearchResult> cand = hybrid(query, candK);
        if (cand.size() <= 1) {
            return truncate(cand, topK);
        }
        List<String> docs = new ArrayList<>(cand.size());
        for (SearchResult r : cand) {
            docs.add(r.getContent());
        }
        try {
            List<RerankService.Scored> scored = rerankService.rerank(query, docs, candK);
            if (scored.isEmpty()) {
                return truncate(cand, topK);
            }
            List<SearchResult> out = new ArrayList<>(Math.min(topK, scored.size()));
            for (RerankService.Scored s : scored) {
                if (s.index >= 0 && s.index < cand.size()) {
                    SearchResult r = cand.get(s.index);
                    r.setRerankScore((float) s.score);
                    out.add(r);
                    if (out.size() >= topK) {
                        break;
                    }
                }
            }
            return out.isEmpty() ? truncate(cand, topK) : out;
        } catch (Exception e) {
            logger.warn("rerank 失败，降级为 RRF 顺序: {}", e.getMessage());
            return truncate(cand, topK);
        }
    }

    private static List<SearchResult> truncate(List<SearchResult> list, int topK) {
        return list.size() <= topK ? list : list.subList(0, topK);
    }

    public String getDefaultMode() {
        return defaultMode;
    }

    public int getCandidateK() {
        return candidateK;
    }
}
