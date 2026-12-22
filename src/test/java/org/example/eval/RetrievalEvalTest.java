package org.example.eval;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.example.config.MilvusProperties;
import org.example.service.RetrievalService;
import org.example.service.VectorSearchService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 检索层评测（span 覆盖口径）：读 eval/gold-set.csv 的 dev 题，调真实检索，
 * 把返回分片映射回原文区间，按“黄金区间被覆盖的比例”判定命中，算 HitRate@5 / Recall@5 / MRR@10 / 二值 nDCG@5。
 *
 * gold 口径：
 *   - 首选 `gold_spans` 列，格式 `文件名@起始-结束;文件名@起始-结束`，坐标为原文中该答案片段的字符区间（左闭右开）。
 *   - 当 `gold_spans` 为空时，回退到旧的 `gold_refs`（`文件名#chunkIndex`）做字符串相等判定，便于灰度。
 *
 * 命中判定：同一文件内，overlap(黄金区间, 分片区间) / len(黄金区间) >= 0.3 视为该黄金区间被该分片覆盖。
 * 这样 chunk 参数（大小/重叠/序号）变化不会让标注失效，只需原文不变。
 *
 * 运行（在仓库根目录，先注入 .env）：
 *   $env:DASHSCOPE_API_KEY="..."; $env:MILVUS_URI="..."; $env:MILVUS_TOKEN="..."; $env:APP_API_KEY="local-eval"
 *   mvn -q -Dtest=RetrievalEvalTest test
 *
 * 缺少 DASHSCOPE_API_KEY 时自动跳过，不影响 mvn test。
 * 输出：eval/retrieval-sweep/report-baseline.md + 控制台摘要。
 */
@SpringBootTest(properties={"milvus.collection-name=argus_eval","rag.retrieval.bm25.dir=aiops-docs"}, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@EnabledIfEnvironmentVariable(named = "ARGUS_RUN_EVAL", matches = "true")
@EnabledIfEnvironmentVariable(named = "DASHSCOPE_API_KEY", matches = ".+")
class RetrievalEvalTest {

    private static final int TOP_K = 10;
    private static final int HIT_K = 5;
    /** 黄金区间被分片覆盖的最低比例，达到即判为覆盖。 */
    private static final double HIT_OVERLAP = 0.3;

    @Autowired
    private RetrievalService retrievalService;

    @Autowired
    private MilvusProperties milvusProperties;

    @Test
    void runBaseline() throws Exception {
        Path root = Paths.get(System.getProperty("user.dir"));
        // 可用 -Deval.goldFile=eval/gold-set-v2.csv 指定评测集，默认 gold-set.csv
        String goldName = System.getProperty("eval.goldFile", "eval/gold-set.csv");
        Path goldFile = root.resolve(goldName);
        // 检索模式：-Dretrieval.mode=vector|hybrid|hybrid+rerank，默认用配置
        String mode = System.getProperty("retrieval.mode", retrievalService.getDefaultMode());
        boolean vectorMode = RetrievalService.MODE_VECTOR.equalsIgnoreCase(mode);
        String reportName = vectorMode ? "eval/retrieval-sweep/report-baseline.md"
                : "eval/retrieval-sweep/report-" + mode.replace('+', '_') + ".md";
        Path reportFile = root.resolve(reportName);
        Files.createDirectories(reportFile.getParent());

        List<Map<String, String>> rows = readCsv(goldFile);
        if (rows.isEmpty()) {
            throw new IllegalStateException("评测集为空: " + goldFile);
        }

        List<QueryResult> results = new ArrayList<>();
        List<RefuseResult> refuses = new ArrayList<>();

        for (Map<String, String> row : rows) {
            String qid = row.getOrDefault("qid", "");
            String query = row.getOrDefault("query", "");
            String split = row.getOrDefault("split", "dev").trim();
            if (!"dev".equals(split)) {
                continue; // holdout 冻结，不在基线里跑
            }
            if ("1".equals(row.getOrDefault("should_refuse", "0").trim())) {
                refuses.add(evalRefuse(qid, query, mode));
                continue;
            }
            results.add(evalQuery(row, query, mode));
        }

        String summary = summarize(results, mode);
        writeReport(reportFile, results, refuses, summary, goldName, mode);

        System.out.println(summary);
        System.out.println("报告 -> " + reportFile.toAbsolutePath());
    }

    private QueryResult evalQuery(Map<String, String> row, String query, String mode) {
        String qid = row.getOrDefault("qid", "");
        List<GoldSpan> goldSpans = parseGoldSpans(row.getOrDefault("gold_spans", ""));
        List<String> goldRefs = splitRefs(row.getOrDefault("gold_refs", ""));
        // 修订标注：required_spans 只含经复核确认必要的证据；缺失时回退原标注
        List<GoldSpan> requiredSpans = parseGoldSpans(row.getOrDefault("required_spans", ""));
        if (requiredSpans.isEmpty()) {
            requiredSpans = goldSpans;
        }
        boolean spanMode = !goldSpans.isEmpty();

        QueryResult r = new QueryResult();
        r.qid = qid;
        r.query = query;
        r.mode = spanMode ? "span" : "ref";
        r.goldCount = spanMode ? goldSpans.size() : goldRefs.size();
        r.requiredCount = spanMode ? requiredSpans.size() : goldRefs.size();
        if (spanMode) {
            for (GoldSpan g : goldSpans) {
                r.goldDesc.add(g.file + "@" + g.start + "-" + g.end);
            }
        } else {
            r.goldDesc.addAll(goldRefs);
        }

        try {
            long t0 = System.nanoTime();
            List<VectorSearchService.SearchResult> searchResults =
                    retrievalService.retrieve(query, TOP_K, mode);
            r.latencyMs = (System.nanoTime() - t0) / 1_000_000.0;
            List<Hit> hits = new ArrayList<>(searchResults.size());
            for (VectorSearchService.SearchResult sr : searchResults) {
                hits.add(toHit(sr));
            }
            for (Hit h : hits) {
                r.retrievedDesc.add(h.describe());
                if (spanMode && !h.hasSpan()) {
                    r.noSpanHits++;
                }
            }
            r.topScore = hits.isEmpty() ? 0f : hits.get(0).score;

            List<Hit> top = hits.subList(0, Math.min(HIT_K, hits.size()));

            if (spanMode) {
                // Recall@5：每个黄金区间是否被 top-5 中任意分片覆盖
                int covered = 0;
                boolean allCovered = !goldSpans.isEmpty();
                for (GoldSpan g : goldSpans) {
                    boolean ok = false;
                    for (Hit h : top) {
                        if (spanCovers(g, h)) {
                            ok = true;
                            break;
                        }
                    }
                    if (ok) {
                        covered++;
                    } else {
                        allCovered = false;
                    }
                }
                r.hit = covered > 0;
                r.allCovered = allCovered;
                r.recall = goldSpans.isEmpty() ? 0 : (double) covered / goldSpans.size();

                for (int i = 0; i < hits.size() && i < 10; i++) {
                    if (hitTouchesAnyGold(hits.get(i), goldSpans)) {
                        r.firstRank = i + 1;
                        break;
                    }
                }
                r.mrr = r.firstRank > 0 ? 1.0 / r.firstRank : 0;

                double dcg = 0;
                for (int i = 0; i < top.size(); i++) {
                    if (hitTouchesAnyGold(top.get(i), goldSpans)) {
                        dcg += 1.0 / (Math.log(i + 2) / Math.log(2));
                    }
                }
                int ideal = Math.min(HIT_K, goldSpans.size());
                double idcg = 0;
                for (int i = 0; i < ideal; i++) {
                    idcg += 1.0 / (Math.log(i + 2) / Math.log(2));
                }
                r.ndcg = idcg > 0 ? dcg / idcg : 0;

                // 仅必需证据：修订标注下“答全”的真实门槛
                int reqCovered = 0;
                boolean reqAll = !requiredSpans.isEmpty();
                for (GoldSpan g : requiredSpans) {
                    boolean ok = false;
                    for (Hit h : top) {
                        if (spanCovers(g, h)) {
                            ok = true;
                            break;
                        }
                    }
                    if (ok) {
                        reqCovered++;
                    } else {
                        reqAll = false;
                    }
                }
                r.requiredComplete = reqAll;
                r.requiredRecall = requiredSpans.isEmpty() ? 0 : (double) reqCovered / requiredSpans.size();
            } else {
                // 旧口径回退：按 文件名#chunkIndex 字符串相等
                List<String> topRefs = new ArrayList<>();
                for (Hit h : top) {
                    topRefs.add(h.legacyRef);
                }
                long hitCount = goldRefs.stream().filter(topRefs::contains).count();
                r.hit = hitCount > 0;
                r.allCovered = hitCount == goldRefs.size() && !goldRefs.isEmpty();
                r.recall = goldRefs.isEmpty() ? 0 : (double) hitCount / goldRefs.size();

                for (int i = 0; i < hits.size() && i < 10; i++) {
                    if (goldRefs.contains(hits.get(i).legacyRef)) {
                        r.firstRank = i + 1;
                        break;
                    }
                }
                r.mrr = r.firstRank > 0 ? 1.0 / r.firstRank : 0;

                double dcg = 0;
                for (int i = 0; i < top.size(); i++) {
                    if (goldRefs.contains(top.get(i).legacyRef)) {
                        dcg += 1.0 / (Math.log(i + 2) / Math.log(2));
                    }
                }
                int ideal = Math.min(HIT_K, goldRefs.size());
                double idcg = 0;
                for (int i = 0; i < ideal; i++) {
                    idcg += 1.0 / (Math.log(i + 2) / Math.log(2));
                }
                r.ndcg = idcg > 0 ? dcg / idcg : 0;
                // ref 模式下无必需证据细分，沿用原口径
                r.requiredComplete = r.allCovered;
                r.requiredRecall = r.recall;
            }
        } catch (Exception e) {
            r.error = e.getClass().getSimpleName() + ": " + e.getMessage();
        }
        return r;
    }

    private RefuseResult evalRefuse(String qid, String query, String mode) {
        RefuseResult r = new RefuseResult();
        r.qid = qid;
        r.query = query;
        try {
            List<VectorSearchService.SearchResult> hits = retrievalService.retrieve(query, TOP_K, mode);
            r.count = hits.size();
            r.topScore = hits.isEmpty() ? 0f : hits.get(0).getScore();
        } catch (Exception e) {
            r.error = e.getClass().getSimpleName() + ": " + e.getMessage();
        }
        return r;
    }

    /** 同一文件内，黄金区间被分片覆盖的比例 >= 阈值。 */
    static boolean spanCovers(GoldSpan g, Hit h) {
        if (!h.hasSpan() || !g.file.equals(h.file)) {
            return false;
        }
        int goldLen = g.end - g.start;
        if (goldLen <= 0) {
            return false;
        }
        int inter = Math.max(0, Math.min(g.end, h.end) - Math.max(g.start, h.start));
        return (double) inter / goldLen >= HIT_OVERLAP;
    }

    private static boolean hitTouchesAnyGold(Hit h, List<GoldSpan> goldSpans) {
        for (GoldSpan g : goldSpans) {
            if (spanCovers(g, h)) {
                return true;
            }
        }
        return false;
    }

    private String summarize(List<QueryResult> results, String mode) {
        long ok = results.stream().filter(r -> r.error == null).count();
        long spanMode = results.stream().filter(r -> r.error == null && "span".equals(r.mode)).count();
        long refMode = results.stream().filter(r -> r.error == null && "ref".equals(r.mode)).count();
        int noSpanHits = results.stream().filter(r -> r.error == null).mapToInt(r -> r.noSpanHits).sum();
        double hitRate = results.stream().filter(r -> r.error == null && r.hit).count() / (double) Math.max(ok, 1);
        double recall = results.stream().filter(r -> r.error == null).mapToDouble(r -> r.recall).average().orElse(0);
        double allCov = results.stream().filter(r -> r.error == null && r.allCovered).count() / (double) Math.max(ok, 1);
        double reqCov = results.stream().filter(r -> r.error == null && r.requiredComplete).count() / (double) Math.max(ok, 1);
        double reqRecall = results.stream().filter(r -> r.error == null).mapToDouble(r -> r.requiredRecall).average().orElse(0);
        double mrr = results.stream().filter(r -> r.error == null).mapToDouble(r -> r.mrr).average().orElse(0);
        double ndcg = results.stream().filter(r -> r.error == null).mapToDouble(r -> r.ndcg).average().orElse(0);
        List<Double> lat = results.stream().filter(r -> r.error == null)
                .map(r -> r.latencyMs).sorted().toList();
        double p50 = percentile(lat, 0.50);
        double p95 = percentile(lat, 0.95);
        return String.format(
                "评测完成：有效 %d 条 / %d 条（dev 可答题）｜span 口径 %d 条，ref 回退 %d 条%n"
                        + "HitRate@5=%.1f%%  Recall@5=%.1f%%  证据完整率@5=%.1f%%  MRR@10=%.3f  nDCG@5=%.3f%n"
                        + "要点完整率@5=%.1f%%  要点Recall@5=%.1f%%（required_spans，缺失回退原标注）%n"
                        + "检索耗时 P50=%.0fms  P95=%.0fms（含查询向量化）%n"
                        + "overlap阈值=%.2f  缺失偏移的返回分片=%d%n"
                        + "collection=%s  nprobe=%d  topK=%d  mode=%s",
                ok, results.size(), spanMode, refMode, hitRate * 100, recall * 100, allCov * 100, mrr, ndcg,
                reqCov * 100, reqRecall * 100,
                p50, p95,
                HIT_OVERLAP, noSpanHits,
                milvusProperties.getCollectionName(),
                milvusProperties.getSearch().getNprobe(), TOP_K, mode);
    }

    private static double percentile(List<Double> sorted, double p) {
        if (sorted.isEmpty()) {
            return 0;
        }
        int idx = (int) Math.ceil(p * sorted.size()) - 1;
        idx = Math.max(0, Math.min(idx, sorted.size() - 1));
        return sorted.get(idx);
    }

    private void writeReport(Path file, List<QueryResult> results, List<RefuseResult> refuses, String summary, String goldName, String mode) throws Exception {
        StringBuilder md = new StringBuilder();
        md.append("# 检索基线报告（span 覆盖口径）\n\n");
        md.append("- 生成时间：").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append("\n");
        md.append("- 评测集：`").append(goldName).append("`（只跑 dev，holdout 冻结）\n");
        md.append("- 检索模式：`").append(mode).append("`\n");
        md.append("- collection：`").append(milvusProperties.getCollectionName())
          .append("`，nprobe=").append(milvusProperties.getSearch().getNprobe())
          .append("，topK=").append(TOP_K).append("\n");
        md.append("- gold 口径：优先 `gold_spans`（`文件名@起-止`，原文区间），空则回退 `gold_refs`（`文件名#chunkIndex`）\n");
        md.append("- 命中判定：同文件内 overlap(黄金区间, 分片区间)/len(黄金区间) >= ").append(String.format("%.2f", HIT_OVERLAP)).append("\n");
        md.append("- 指标：HitRate@5 命中任一 gold；Recall@5 被覆盖的黄金区间占比；证据完整率@5 全部黄金区间均被覆盖的题占比；MRR@10 首个命中排名倒数；nDCG@5 二值相关\n");
        md.append("- 要点口径：`required_spans` 为经逐块移除复核后的必要证据（缺失则回退 `gold_spans`）；要点完整率@5 为全部必要证据被覆盖的题占比\n\n");

        md.append("## 汇总\n\n```\n").append(summary).append("\n```\n\n");

        md.append("## 逐题\n\n| qid | 口径 | gold数 | 要点数 | top1 | 命中 | 全覆盖@5 | 要点全覆盖@5 | 首个gold排名 | Recall@5 | nDCG@5 | 耗时ms | 最高分 |\n");
        md.append("|---|---|---:|---:|---|---|---|---|---:|---:|---:|---:|---:|\n");
        for (QueryResult r : results) {
            String top1 = r.retrievedDesc.isEmpty() ? "-" : r.retrievedDesc.get(0);
            md.append("| ").append(r.qid)
              .append(" | ").append(r.mode)
              .append(" | ").append(r.goldCount)
              .append(" | ").append(r.requiredCount)
              .append(" | ").append(top1)
              .append(" | ").append(r.error != null ? "ERROR" : (r.hit ? "是" : "否"))
              .append(" | ").append(r.error != null ? "-" : (r.allCovered ? "是" : "否"))
              .append(" | ").append(r.error != null ? "-" : (r.requiredComplete ? "是" : "否"))
              .append(" | ").append(r.firstRank == 0 ? "-" : String.valueOf(r.firstRank))
              .append(" | ").append(String.format("%.2f", r.recall))
              .append(" | ").append(String.format("%.2f", r.ndcg))
              .append(" | ").append(String.format("%.0f", r.latencyMs))
              .append(" | ").append(String.format("%.3f", r.topScore))
              .append(" |\n");
        }

        md.append("\n## 无答案题（观察项，暂不判对错）\n\n");
        md.append("| qid | 返回条数 | 最高分 | 备注 |\n|---|---:|---:|---|\n");
        for (RefuseResult r : refuses) {
            md.append("| ").append(r.qid).append(" | ").append(r.count)
              .append(" | ").append(String.format("%.3f", r.topScore))
              .append(" | ").append(r.error == null ? "无过滤阈值，返回非空不代表误答" : r.error)
              .append(" |\n");
        }

        md.append("\n## 说明\n\n");
        md.append("- `ref` 口径表示该题仍是旧 `gold_refs`（chunkIndex）判定，尚未回填 span，结果仅供参考；\n");
        md.append("- 若“缺失偏移的返回分片”大于 0，说明索引里还有旧数据（metadata 无 startIndex/endIndex），需重建索引后再跑；\n");
        md.append("- 无答案题没有分数阈值，当前只能观察返回条数和最高分，拒答率需在实现阈值过滤后再统计。\n");

        Files.writeString(file, md.toString(), StandardCharsets.UTF_8);
    }

    private static Hit toHit(VectorSearchService.SearchResult hit) {
        Hit h = new Hit();
        h.score = hit.getScore();
        try {
            JsonObject meta = JsonParser.parseString(hit.getMetadata()).getAsJsonObject();
            h.file = meta.has("_file_name") ? meta.get("_file_name").getAsString() : "?";
            String idx = meta.has("chunkIndex") ? meta.get("chunkIndex").getAsString() : "?";
            h.legacyRef = h.file + "#" + idx;
            if (meta.has("startIndex") && meta.has("endIndex")) {
                h.start = meta.get("startIndex").getAsInt();
                h.end = meta.get("endIndex").getAsInt();
            }
        } catch (Exception e) {
            h.file = "unknown";
            h.legacyRef = "unknown#" + hit.getId();
        }
        return h;
    }

    static List<GoldSpan> parseGoldSpans(String value) {
        List<GoldSpan> out = new ArrayList<>();
        if (value == null || value.isBlank()) {
            return out;
        }
        for (String part : value.split(";")) {
            String t = part.trim();
            if (t.isEmpty()) {
                continue;
            }
            int at = t.lastIndexOf('@');
            if (at <= 0 || at == t.length() - 1) {
                continue;
            }
            String file = t.substring(0, at).trim();
            String range = t.substring(at + 1).trim();
            int dash = range.indexOf('-');
            if (dash <= 0 || dash == range.length() - 1) {
                continue;
            }
            try {
                int start = Integer.parseInt(range.substring(0, dash).trim());
                int end = Integer.parseInt(range.substring(dash + 1).trim());
                if (end > start) {
                    out.add(new GoldSpan(file, start, end));
                }
            } catch (NumberFormatException ignore) {
                // 跳过格式错误的区间
            }
        }
        return out;
    }

    private static List<String> splitRefs(String value) {
        List<String> refs = new ArrayList<>();
        for (String part : value.split(";")) {
            String t = part.trim();
            if (!t.isEmpty()) {
                refs.add(t);
            }
        }
        return refs;
    }

    /** 只处理本表用到的列：支持引号、字段内换行、"" 转义与 BOM。 */
    private static List<Map<String, String>> readCsv(Path file) throws Exception {
        String text = Files.readString(file, StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        List<List<String>> rows = new ArrayList<>();
        List<String> cur = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        cell.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    cell.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                cur.add(cell.toString());
                cell.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                cur.add(cell.toString());
                cell.setLength(0);
                if (cur.size() > 1 || !cur.get(0).isBlank()) {
                    rows.add(cur);
                }
                cur = new ArrayList<>();
            } else {
                cell.append(c);
            }
        }
        if (cell.length() > 0 || !cur.isEmpty()) {
            cur.add(cell.toString());
            rows.add(cur);
        }
        if (rows.isEmpty()) {
            return List.of();
        }
        List<String> header = rows.get(0);
        List<Map<String, String>> out = new ArrayList<>();
        for (int i = 1; i < rows.size(); i++) {
            List<String> r = rows.get(i);
            if (r.size() == 1 && r.get(0).isBlank()) {
                continue;
            }
            Map<String, String> m = new LinkedHashMap<>();
            for (int j = 0; j < header.size(); j++) {
                m.put(header.get(j), j < r.size() ? r.get(j) : "");
            }
            out.add(m);
        }
        out.sort(Comparator.comparing(m -> m.getOrDefault("qid", "")));
        return out;
    }

    static class GoldSpan {
        final String file;
        final int start;
        final int end;

        GoldSpan(String file, int start, int end) {
            this.file = file;
            this.start = start;
            this.end = end;
        }
    }

    static class Hit {
        String file;
        int start = -1;
        int end = -1;
        String legacyRef;
        float score;

        boolean hasSpan() {
            return start >= 0 && end > start;
        }

        String describe() {
            return hasSpan() ? file + "@" + start + "-" + end : legacyRef;
        }
    }

    static class QueryResult {
        String qid;
        String query;
        String mode;
        int goldCount;
        int requiredCount;
        boolean requiredComplete;
        double requiredRecall;
        List<String> goldDesc = new ArrayList<>();
        List<String> retrievedDesc = new ArrayList<>();
        boolean hit;
        boolean allCovered;
        double recall;
        int firstRank;
        double mrr;
        double ndcg;
        float topScore;
        double latencyMs;
        int noSpanHits;
        String error;
    }

    static class RefuseResult {
        String qid;
        String query;
        int count;
        float topScore;
        String error;
    }
}
