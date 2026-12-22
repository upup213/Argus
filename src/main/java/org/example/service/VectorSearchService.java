package org.example.service;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.milvus.grpc.SearchResults;
import io.milvus.param.R;
import io.milvus.response.SearchResultsWrapper;
import lombok.Getter;
import lombok.Setter;
import org.example.common.BizException;
import org.example.common.ErrorCode;
import org.example.config.MilvusProperties;
import org.example.repository.VectorRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 向量搜索服务
 * 负责从 Milvus 中搜索相似向量
 */
@Service
public class VectorSearchService {

    private static final Logger logger = LoggerFactory.getLogger(VectorSearchService.class);

    @Autowired
    private VectorRepository vectorRepository;

    @Autowired
    private UploadVersions uploadVersions;

    @Autowired
    private VectorEmbeddingService embeddingService;

    @Autowired
    private MilvusProperties milvusProperties;

    /** IVF_FLAT nprobe – injected from milvus.search.nprobe */
    @Value("${milvus.search.nprobe:16}")
    private int nprobe;

    /**
     * 搜索相似文档
     * 
     * @param query 查询文本
     * @param topK 返回最相似的K个结果
     * @return 搜索结果列表
     */
    public List<SearchResult> searchSimilarDocuments(String query, int topK) {
        if (topK < 1 || topK > 100) {
            throw new BizException(ErrorCode.BAD_REQUEST, "topK 必须在 1..100 之间");
        }
        try {
            logger.info("开始搜索相似文档, 查询: {}, topK: {}", query, topK);

            // 1. 将查询文本向量化
            List<Float> queryVector = embeddingService.generateQueryVector(query);
            logger.debug("查询向量生成成功, 维度: {}", queryVector.size());

            // 2. 委托 VectorRepository 执行搜索（COSINE metric, nprobe from config）
            String paramsJson = "{\"nprobe\":" + nprobe + "}";

            var fields=List.of("id", "content", "metadata");
            R<SearchResults> searchResponse;
            if (uploadVersions!=null && uploadVersions.enabled()) {
                try (var lease=uploadVersions.beginRead()) {
                    searchResponse=vectorRepository.search(milvusProperties.getCollectionName(),queryVector,topK,
                            fields,paramsJson,lease.visibility());
                }
            } else {
                searchResponse=vectorRepository.search(milvusProperties.getCollectionName(),queryVector,topK,fields,paramsJson);
            }

            if (searchResponse.getStatus() != 0) {
                throw new RuntimeException("向量搜索失败: " + searchResponse.getMessage());
            }

            // 解析搜索结果
            SearchResultsWrapper wrapper = new SearchResultsWrapper(searchResponse.getData().getResults());
            List<SearchResult> results = new ArrayList<>();

            for (int i = 0; i < wrapper.getRowRecords(0).size(); i++) {
                SearchResult result = new SearchResult();
                result.setId((String) wrapper.getIDScore(0).get(i).get("id"));
                result.setContent((String) wrapper.getFieldData("content", 0).get(i));
                // COSINE: larger score = more similar (opposite of L2)
                result.setScore(wrapper.getIDScore(0).get(i).getScore());
                
                // 解析 metadata
                Object metadataObj = wrapper.getFieldData("metadata", 0).get(i);
                if (metadataObj != null) {
                    result.setMetadata(metadataObj.toString());
                    // 统一标识 source#chunkIndex，便于跨检索模式对齐与引用
                    try {
                        JsonObject meta = JsonParser.parseString(result.getMetadata()).getAsJsonObject();
                        String fileName = meta.has("_file_name") ? meta.get("_file_name").getAsString() : "?";
                        String idx = meta.has("chunkIndex") ? meta.get("chunkIndex").getAsString() : "?";
                        result.setRef(fileName + "#" + idx);
                    } catch (Exception ignore) {
                        result.setRef("unknown#" + result.getId());
                    }
                }

                results.add(result);
            }

            logger.info("搜索完成, 找到 {} 个相似文档", results.size());
            return results;
        } catch (Exception e) {
            logger.error("搜索相似文档失败", e);
            throw new RuntimeException("搜索失败: " + e.getMessage(), e);
        }
    }

    /**
     * 搜索结果类
     */
    @Setter
    @Getter
    public static class SearchResult {
        private String id;
        private String content;
        /** 向量相似度分（COSINE，越大越相似） */
        private float score;
        private String metadata;
        /** 统一标识 source#chunkIndex */
        private String ref;
        /** 关键词召回分（BM25），未启用为 null */
        private Float keywordScore;
        /** RRF 融合分，未启用为 null */
        private Float fusionScore;
        /** 重排分，未启用为 null */
        private Float rerankScore;

    }
}
