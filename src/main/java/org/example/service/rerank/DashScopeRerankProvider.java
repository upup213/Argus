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
 * DashScope 原生重排（`gte-rerank-v2`）。
 * 端点：/api/v1/services/rerank/text-rerank/text-rerank，body {model, input:{query,documents}, parameters}。
 */
@Component
public class DashScopeRerankProvider implements RerankProvider {

    private static final Logger logger = LoggerFactory.getLogger(DashScopeRerankProvider.class);
    private static final String URL =
            "https://dashscope.aliyuncs.com/api/v1/services/rerank/text-rerank/text-rerank";
    private static final int MAX_DOC_CHARS = 1500;

    @Value("${rag.retrieval.rerank.model:gte-rerank-v2}")
    private String model;

    @Value("${rag.retrieval.rerank.timeout-ms:2000}")
    private int timeoutMs;

    @Value("${dashscope.api.key:}")
    private String apiKey;

    private final HttpClient http = HttpClient.newHttpClient();

    @Override
    public String name() {
        return "dashscope";
    }

    @Override
    public boolean available() {
        return apiKey != null && !apiKey.isBlank();
    }

    @Override
    public List<RerankService.Scored> rerank(String query, List<String> documents, int topN) {
        if (!available()) {
            throw new RerankService.RerankException("dashscope rerank 缺少 api key");
        }
        try {
            JsonObject input = new JsonObject();
            input.addProperty("query", query);
            input.add("documents", toJsonArray(documents));

            JsonObject params = new JsonObject();
            params.addProperty("return_documents", false);
            params.addProperty("top_n", Math.min(topN, documents.size()));

            JsonObject body = new JsonObject();
            body.addProperty("model", model);
            body.add("input", input);
            body.add("parameters", params);

            String resp = post(URL, body, true);
            JsonArray results = JsonParser.parseString(resp)
                    .getAsJsonObject().getAsJsonObject("output").getAsJsonArray("results");
            return parseResults(results);
        } catch (RerankService.RerankException e) {
            throw e;
        } catch (Exception e) {
            throw new RerankService.RerankException("dashscope rerank 调用失败: " + e.getMessage(), e);
        }
    }

    private String post(String url, JsonObject body, boolean withAuth) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofMillis(timeoutMs))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()));
        if (withAuth) {
            b.header("Authorization", "Bearer " + apiKey);
        }
        HttpResponse<String> resp = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) {
            throw new RerankService.RerankException("dashscope rerank HTTP " + resp.statusCode()
                    + ": " + resp.body().substring(0, Math.min(120, resp.body().length())));
        }
        return resp.body();
    }

    private static JsonArray toJsonArray(List<String> documents) {
        JsonArray arr = new JsonArray();
        for (String d : documents) {
            String t = d == null ? "" : d;
            arr.add(t.length() > MAX_DOC_CHARS ? t.substring(0, MAX_DOC_CHARS) : t);
        }
        return arr;
    }

    private static List<RerankService.Scored> parseResults(JsonArray results) {
        List<RerankService.Scored> scored = new ArrayList<>(results.size());
        for (JsonElement e : results) {
            JsonObject o = e.getAsJsonObject();
            scored.add(new RerankService.Scored(o.get("index").getAsInt(),
                    o.get("relevance_score").getAsDouble()));
        }
        scored.sort((a, b) -> Double.compare(b.score, a.score));
        return scored;
    }
}
