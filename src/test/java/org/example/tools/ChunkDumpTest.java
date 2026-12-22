package org.example.tools;

import org.example.config.DocumentChunkConfig;
import org.example.dto.DocumentChunk;
import org.example.service.DocumentChunkService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * 只读工具：按 DocumentChunkService 的真实逻辑导出分片清单，供评测标注使用。
 *
 * 运行：mvn -q -Dtest=ChunkDumpTest test
 * 输出：
 *   eval/chunks.md       索引表（source#chunkIndex、标题、长度、起始位置、前 50 字）
 *   eval/chunks-full.md  全文（标注时判断处理方案是否在同一块里）
 *
 * 说明：不连接 Milvus、不调用模型，只读 aiops-docs 下的 Markdown。
 */
class ChunkDumpTest {

    private static final int PREVIEW_LEN = 50;

    /** 可通过 -Dchunk.maxTokens=288 覆盖，用于多档对比 */
    private static final int maxTokens = Integer.getInteger("chunk.maxTokens", 512);
    private static final int overlapTokens = Integer.getInteger("chunk.overlapTokens", 64);

    @Test
    void dumpChunks() throws Exception {
        Path repoRoot = Paths.get(System.getProperty("user.dir"));
        Path docsDir = repoRoot.resolve("aiops-docs");
        org.junit.jupiter.api.Assumptions.assumeTrue(Files.isDirectory(docsDir), "未准备评测语料");
        Path indexFile = repoRoot.resolve("eval/chunks.md");
        Path fullFile = repoRoot.resolve("eval/chunks-full.md");
        Path csvFile = repoRoot.resolve("eval/chunks-full.csv");

        DocumentChunkConfig config = new DocumentChunkConfig();
        config.setMaxTokens(maxTokens);
        config.setOverlapTokens(overlapTokens);
        config.setMinChars(60);
        config.setMaxChars(4000);

        DocumentChunkService chunkService = new DocumentChunkService();
        ReflectionTestUtils.setField(chunkService, "chunkConfig", config);

        List<Path> docs;
        try (Stream<Path> stream = Files.walk(docsDir)) {
            docs = stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(".md"))
                    .sorted(Comparator.comparing(Path::toString))
                    .toList();
        }

        org.junit.jupiter.api.Assumptions.assumeFalse(docs.isEmpty(), "空语料不可覆盖评测记录");
        StringBuilder md = new StringBuilder();
        md.append("# 分片清单（自动生成，勿手改）\n\n");
        md.append("- 生成命令：`mvn -q -Dtest=ChunkDumpTest test`\n");
        md.append("- 分片参数：maxTokens=").append(config.getMaxTokens())
          .append("，overlapTokens=").append(config.getOverlapTokens()).append("\n");
        md.append("- 语料目录：`aiops-docs/`\n");
        md.append("- 标注用 `source#chunkIndex`；`start`⇢`end` 为该分片在原文中的字符区间（左闭右开，已按原文对齐）\n\n");

        StringBuilder fullMd = new StringBuilder();
        fullMd.append("# 分片全文（自动生成，勿手改）\n\n");
        fullMd.append("- 用途：标注时确认 `处理方案` 是否与 `特征` 在同一块里，避免只看 preview 误判\n");
        fullMd.append("- 分片参数：maxTokens=").append(config.getMaxTokens())
              .append("，overlapTokens=").append(config.getOverlapTokens()).append("\n\n");

        StringBuilder csv = new StringBuilder("\uFEFF");
        csv.append("source,chunk_index,chunk_ref,title,len,start,end,content\n");

        int fileCount = 0;
        int totalChunks = 0;
        List<String> summary = new ArrayList<>();

        for (Path doc : docs) {
            String content = Files.readString(doc, StandardCharsets.UTF_8);
            List<DocumentChunk> chunks = chunkService.chunkDocument(content, doc.toString());
            String name = doc.getFileName().toString();
            fileCount++;
            totalChunks += chunks.size();
            summary.add(String.format("| %s | %d |", name, chunks.size()));

            md.append("## ").append(name).append(" (").append(chunks.size()).append(" 片)\n\n");
            md.append("| source#chunkIndex | title | len | start | preview(50) |\n");
            md.append("|---|---|---:|---:|---|\n");

            fullMd.append("## ").append(name).append(" (").append(chunks.size()).append(" 片)\n\n");

            for (DocumentChunk c : chunks) {
                String title = c.getTitle() == null ? "-" : c.getTitle().replace("|", "｜");
                String ref = name + "#" + c.getChunkIndex();

                md.append("| ").append(ref)
                  .append(" | ").append(title)
                  .append(" | ").append(c.getContent().length())
                  .append(" | ").append(c.getStartIndex())
                  .append(" | ").append(preview(c.getContent()))
                  .append(" |\n");

                fullMd.append("### ").append(ref)
                      .append("  ｜  ").append(title)
                      .append("  ｜  len=").append(c.getContent().length())
                      .append("  ｜  start=").append(c.getStartIndex())
                      .append("\n\n")
                      .append(c.getContent())
                      .append("\n\n---\n\n");

                csv.append(csvCell(name)).append(',')
                   .append(c.getChunkIndex()).append(',')
                   .append(csvCell(ref)).append(',')
                   .append(csvCell(title)).append(',')
                   .append(c.getContent().length()).append(',')
                   .append(c.getStartIndex()).append(',')
                   .append(c.getEndIndex()).append(',')
                   .append(csvCell(c.getContent())).append('\n');
            }
            md.append("\n");
        }

        md.append("## 汇总\n\n| 文档 | 分片数 |\n|---|---:|\n");
        summary.forEach(s -> md.append(s).append('\n'));

        Files.createDirectories(indexFile.getParent());
        Files.writeString(indexFile, md.toString(), StandardCharsets.UTF_8);
        Files.writeString(fullFile, fullMd.toString(), StandardCharsets.UTF_8);
        Files.writeString(csvFile, csv.toString(), StandardCharsets.UTF_8);

        System.out.printf("分片导出完成：%d 篇文档，%d 个分片%n  索引 -> %s%n  全文 -> %s%n  表格 -> %s%n",
                fileCount, totalChunks, indexFile.toAbsolutePath(),
                fullFile.toAbsolutePath(), csvFile.toAbsolutePath());
    }

    private static String csvCell(String value) {
        return "\"" + (value == null ? "" : value.replace("\"", "\"\"")) + "\"";
    }

    private static String preview(String text) {
        String flat = text.replaceAll("\\s+", " ").trim().replace("|", "｜");
        return flat.length() > PREVIEW_LEN ? flat.substring(0, PREVIEW_LEN) + "…" : flat;
    }
}
