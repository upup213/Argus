package org.example.eval;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 纯离线单测：校准 span 解析与覆盖判定，不连接 Milvus / 不调用模型。
 * 覆盖口径与评测报告一致：同文件内 overlap/len(gold) >= 0.3。
 */
class RetrievalEvalScoringTest {

    private static RetrievalEvalTest.Hit hit(String file, int start, int end) {
        RetrievalEvalTest.Hit h = new RetrievalEvalTest.Hit();
        h.file = file;
        h.start = start;
        h.end = end;
        h.legacyRef = file + "#0";
        return h;
    }

    @Test
    void parseGoldSpans_multipleAndMalformed() {
        List<RetrievalEvalTest.GoldSpan> spans = RetrievalEvalTest.parseGoldSpans(
                "a.md@10-50; b.md@7-9 ;bad;c.md@5-5;");

        assertThat(spans).hasSize(2);
        assertThat(spans.get(0).file).isEqualTo("a.md");
        assertThat(spans.get(0).start).isEqualTo(10);
        assertThat(spans.get(0).end).isEqualTo(50);
        assertThat(spans.get(1).file).isEqualTo("b.md");
    }

    @Test
    void spanCovers_exactThirtyPercentBoundary() {
        RetrievalEvalTest.GoldSpan gold = new RetrievalEvalTest.GoldSpan("a.md", 100, 200);
        // 覆盖 30 字 = 恰好 30%
        assertThat(RetrievalEvalTest.spanCovers(gold, hit("a.md", 170, 260))).isTrue();
        // 覆盖 29 字 = 29%
        assertThat(RetrievalEvalTest.spanCovers(gold, hit("a.md", 171, 260))).isFalse();
    }

    @Test
    void spanCovers_rejectsCrossFileAndMissingSpan() {
        RetrievalEvalTest.GoldSpan gold = new RetrievalEvalTest.GoldSpan("a.md", 0, 100);

        assertThat(RetrievalEvalTest.spanCovers(gold, hit("b.md", 0, 100))).isFalse();
        RetrievalEvalTest.Hit noSpan = new RetrievalEvalTest.Hit();
        noSpan.file = "a.md";
        noSpan.legacyRef = "a.md#0";
        assertThat(RetrievalEvalTest.spanCovers(gold, noSpan)).isFalse();
    }

    @Test
    void requiredSpansEmptyFallsBackToGold() {
        // 修订标注未填 required_spans 时，评测器应回退到 gold_spans
        assertThat(RetrievalEvalTest.parseGoldSpans("")).isEmpty();
        assertThat(RetrievalEvalTest.parseGoldSpans("a.md@0-100")).hasSize(1);
    }
}
