package org.example.service;

import org.example.config.DocumentChunkConfig;
import org.example.dto.DocumentChunk;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentChunkServiceTest {

    private DocumentChunkService service;

    @BeforeEach
    void setUp() {
        service = new DocumentChunkService();
        DocumentChunkConfig config = new DocumentChunkConfig();
        config.setMaxTokens(512);
        config.setOverlapTokens(64);
        config.setMinChars(60);
        config.setMaxChars(4000);
        ReflectionTestUtils.setField(service, "chunkConfig", config);
    }

    @Test
    void chunkDocument_nullContent_returnsEmptyList() {
        assertThat(service.chunkDocument(null, "test.md")).isEmpty();
    }

    @Test
    void chunkDocument_blankContent_returnsEmptyList() {
        assertThat(service.chunkDocument("   \n  \t ", "test.md")).isEmpty();
    }

    @Test
    void chunkDocument_withHeadings_splitsByTitle() {
        String body1 = "这是一段足够长的正文内容，用来避免被当成空壳块而丢弃。".repeat(3);
        String body2 = "这是第二段足够长的正文内容，同样用于验证标题切分的行为是否正确。".repeat(3);
        String content = "# 标题一\n" + body1 + "\n\n## 标题二\n" + body2;

        List<DocumentChunk> chunks = service.chunkDocument(content, "test.md");

        assertThat(chunks).hasSize(2);
        assertThat(chunks.get(0).getTitle()).isEqualTo("标题一");
        assertThat(chunks.get(1).getTitle()).isEqualTo("标题二");
    }

    @Test
    void chunkDocument_titleOnlySection_isDropped() {
        String body = "正文内容足够长，确保这一节不会被当成空壳块处理。".repeat(3);
        String content = "## 排查步骤\n### 步骤1 获取时间\n" + body;

        List<DocumentChunk> chunks = service.chunkDocument(content, "test.md");

        assertThat(chunks).allMatch(c -> c.getContent().length() >= 20);
        assertThat(chunks).noneMatch(c -> c.getContent().trim().equals("## 排查步骤"));
    }

    @Test
    void chunkDocument_exceedsMaxTokens_splitsWithOverlap() {
        String para1 = "甲".repeat(400);
        String para2 = "乙".repeat(400);
        String para3 = "丙".repeat(400);
        String content = para1 + "\n\n" + para2 + "\n\n" + para3;

        List<DocumentChunk> chunks = service.chunkDocument(content, "test.md");

        assertThat(chunks.size()).isGreaterThanOrEqualTo(3);
        assertThat(chunks.get(0).getContent()).startsWith("甲");
        assertThat(chunks.get(1).getContent()).contains("乙");
    }

    @Test
    void chunkDocument_longTable_repeatsHeaderInEachChunk() {
        StringBuilder table = new StringBuilder("| 错误码 | 含义 |\n|---|---|\n");
        for (int i = 0; i < 400; i++) {
            table.append("| CODE_").append(i).append(" | 这是第").append(i).append("条错误码的说明文字 |\n");
        }
        List<DocumentChunk> chunks = service.chunkDocument(table.toString(), "test.md");

        assertThat(chunks.size()).isGreaterThan(1);
        for (DocumentChunk chunk : chunks) {
            assertThat(chunk.getContent()).contains("| 错误码 | 含义 |");
        }
    }

    @Test
    void estimateTokens_cjkAndEnglish_returnsReasonableCount() {
        assertThat(DocumentChunkService.estimateTokens("中文四个字")).isEqualTo(5);
        assertThat(DocumentChunkService.estimateTokens("abcdefgh")).isEqualTo(2);
        assertThat(DocumentChunkService.estimateTokens("")).isZero();
    }

    @Test
    void getOverlapText_sentenceBoundary_truncatesAtSentenceEnd() {
        String text = "A".repeat(200) + "这是句子结尾。这里是后半段";
        String result = ReflectionTestUtils.invokeMethod(service, "getOverlapText", text);

        assertThat(result).isEqualTo("这里是后半段");
    }
}
