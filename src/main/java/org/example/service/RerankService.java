package org.example.service;

import org.example.service.rerank.RerankProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 重排门面：按 `rag.retrieval.rerank.provider` 选择具体 {@link RerankProvider}
 * （内置 `dashscope` 原生、`http` 通用风格），统一失败语义。
 *
 * 失败策略：provider 未启用/不可用/调用异常都抛 {@link RerankException}，
 * 由 {@code RetrievalService} 降级回 RRF 顺序，不阻断检索。
 */
@Service
public class RerankService {

    @Autowired
    private List<RerankProvider> providers;

    @Value("${rag.retrieval.rerank.enabled:true}")
    private boolean enabled;

    @Value("${rag.retrieval.rerank.provider:dashscope}")
    private String providerName;

    /** 重排结果：原始下标 + 相关性分。 */
    public static class Scored {
        public final int index;
        public final double score;

        public Scored(int index, double score) {
            this.index = index;
            this.score = score;
        }
    }

    public static class RerankException extends RuntimeException {
        public RerankException(String message) {
            super(message);
        }

        public RerankException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    public boolean isEnabled() {
        RerankProvider p = findProvider();
        return enabled && p != null && p.available();
    }

    /**
     * 对 documents 做重排，返回按相关性降序的 (原下标, 分数)，只返回前 topN 条。
     */
    public List<Scored> rerank(String query, List<String> documents, int topN) {
        if (!enabled) {
            throw new RerankException("rerank 未启用");
        }
        RerankProvider provider = findProvider();
        if (provider == null) {
            throw new RerankException("未知 rerank provider: " + providerName);
        }
        if (!provider.available()) {
            throw new RerankException("rerank provider 不可用: " + providerName);
        }
        if (documents == null || documents.isEmpty()) {
            return List.of();
        }
        return provider.rerank(query, documents, topN);
    }

    private RerankProvider findProvider() {
        if (providers == null) {
            return null;
        }
        for (RerankProvider p : providers) {
            if (p.name().equalsIgnoreCase(providerName)) {
                return p;
            }
        }
        return null;
    }
}
