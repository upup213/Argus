package org.example.service.rerank;

import org.example.service.RerankService;

import java.util.List;

/**
 * 重排 provider 抽象：不同供应商/自托管服务实现同一接口，由 {@link RerankService} 按配置选择。
 */
public interface RerankProvider {

    /** provider 名称，对应 `rag.retrieval.rerank.provider`。 */
    String name();

    /** 是否已配置可用（有地址/密钥等）。 */
    boolean available();

    /**
     * 对文档重排，返回按相关性降序的 (原下标, 分数)。
     * 失败时抛 {@link RerankService.RerankException}，由上层降级。
     */
    List<RerankService.Scored> rerank(String query, List<String> documents, int topN);
}
