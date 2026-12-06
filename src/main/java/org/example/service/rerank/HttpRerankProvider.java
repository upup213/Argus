package org.example.service.rerank;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.example.service.RerankService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 通用 HTTP 重排 provider，适配常见“OpenAI/Jina/Cohere v2 风格”的重排接口：
 *   POST {base-url}
 *   body: {"model": "...", "query": "...", "documents": ["..."], "top_n": N}
 *   resp: {"results":[{"index":0,"relevance_score":0.9}, ...]}  或 [{ "index":0,"score":0.9 }]
 *
 * 可用于 Jina Rerank、Cohere v2 rerank、以及自建的兼容服务。
 * 若接口字段不同，只需改这里或在 base-url 前加一层适配网关。
 */
@Component
public class HttpRerankProvider implements RerankProvider {

    private static final Logger logger = LoggerFactory.getLogger(HttpRerankProvider.class);
    private static final int MAX_DOC_CHARS = 1500;

    @Value("${rag.retrieval.rerank.http.base-url:}")
    private String baseUrl;

    @Value("${rag.retrieval.rerank.http.api-key:}")
    private String apiKey;

    @Value("${rag.retrieval.rerank.http.model:rerank}")
    private String model;

    @Value("${rag.retrieval.rerank.timeout-ms:2000}")
    private int timeoutMs;

    private final HttpClient http = HttpClient.newHttpClient();

    @Override
    public String name() {
        return "http";
    }

    @Override
    public boolean available() {
        return baseUrl != null && !baseUrl.isBlank();
    }

    @Override
    public List<RerankService.Scored> rerank(String query, List<String> documents, int topN) {
        if (!available()) {
            throw new RerankService.RerankException("http rerank 未配置 base-url");
        }
        try {
            JsonArray docs = new JsonArray();
            for (String d : documents) {
                String t = d == null ? "" : d;
                docs.add(t.length() > MAX_DOC_CHARS ? t.substring(0, MAX_DOC_CHARS) : t);
            }
            JsonObject body = new JsonObject();
            body.addProperty("model", model);
            body.addProperty("query", query);
            body.add("documents", docs);
            body.addProperty("top_n", Math.min(topN, documents.size()));

            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(baseUrl))
                    .timeout(Duration.ofMillis(timeoutMs))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString()));
            if (apiKey != null && !apiKey.isBlank()) {
                b.header("Authorization", "Bearer " + apiKey);
            }

            HttpResponse<String> resp = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) {
                throw new RerankService.RerankException("http rerank HTTP " + resp.statusCode()
                        + ": " + resp.body().substring(0, Math.min(120, resp.body().length())));
            }
            return parse(resp.body());
        } catch (RerankService.RerankException e) {
            throw e;
        } catch (Exception e) {
            throw new RerankService.RerankException("http rerank 调用失败: " + e.getMessage(), e);
        }
    }

    /** 兼容 {"results":[...]} 与裸数组 [...{index, score}] 两种返回。 */
    private static List<RerankService.Scored> parse(String body) {
        JsonElement root = JsonParser.parseString(body);
        JsonArray results;
        if (root.isJsonObject() && root.getAsJsonObject().has("results")) {
            results = root.getAsJsonObject().getAsJsonArray("results");
        } else if (root.isJsonArray()) {
            results = root.getAsJsonArray();
        } else {
            throw new RerankService.RerankException("http rerank 返回格式无法识别");
        }
        List<RerankService.Scored> scored = new ArrayList<>(results.size());
        for (JsonElement e : results) {
            JsonObject o = e.getAsJsonObject();
            int index = o.get("index").getAsInt();
            double score = o.has("relevance_score")
                    ? o.get("relevance_score").getAsDouble()
                    : o.get("score").getAsDouble();
            scored.add(new RerankService.Scored(index, score));
        }
        scored.sort((a, b) -> Double.compare(b.score, a.score));
        return scored;
    }
}
