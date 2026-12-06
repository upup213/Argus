package org.example.service;

import org.example.config.DocumentChunkConfig;
import org.example.dto.DocumentChunk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 文档分片服务
 * 负责将长文档切分为多个有语义完整性的小片段。
 *
 * 切分策略：
 * 1. 按 Markdown 标题切章节，只有标题没有正文的章节被丢弃（不产生空壳块）；
 * 2. 章节内按段落聚合，累计 token 不超过 maxTokens；
 * 3. 单个段落超长时按行切分，表格切分后每块重复表头；
 * 4. 切分后字符数低于 minChars 的块尝试并入相邻块；
 * 5. 切分完成后按原文重新对齐每个分片的 startIndex/endIndex，保证偏移可用于评测的 span 覆盖判定。
 */
@Service
public class DocumentChunkService {

    private static final Logger logger = LoggerFactory.getLogger(DocumentChunkService.class);

    @Autowired
    private DocumentChunkConfig chunkConfig;

    /**
     * 智能分片文档
     *
     * @param content  文档内容
     * @param filePath 文件路径（用于日志）
     * @return 文档分片列表
     */
    public List<DocumentChunk> chunkDocument(String content, String filePath) {
        List<DocumentChunk> chunks = new ArrayList<>();

        if (content == null || content.trim().isEmpty()) {
            logger.warn("文档内容为空: {}", filePath);
            return chunks;
        }

        List<Section> sections = splitByHeadings(content);
        sections = dropTitleOnlySections(sections);

        int globalChunkIndex = 0;
        for (Section section : sections) {
            List<DocumentChunk> sectionChunks = chunkSection(section, globalChunkIndex);
            chunks.addAll(sectionChunks);
            globalChunkIndex += sectionChunks.size();
        }

        chunks = mergeSmallChunks(chunks);

        for (int i = 0; i < chunks.size(); i++) {
            chunks.get(i).setChunkIndex(i);
        }

        // 用原文重新对齐每个分片的 startIndex/endIndex：
        // 切分过程对单元做了 trim 与重排，累加出的偏移会漂移，这里按分片内容在原文中的真实位置覆盖，
        // 保证“原文 span -> 分片 span”的覆盖判定可用（评测口径需要）。
        alignOffsetsToSource(content, chunks);

        logger.info("文档分片完成: {} -> {} 个分片", filePath, chunks.size());
        return chunks;
    }

    /** 回溯窗口：允许在上一分片结束位置之前这么多“非空白字符”内查找，用于相邻分片的重叠区。 */
    private static final int ALIGN_BACK_WINDOW = 400;

    /**
     * 把每个分片的 startIndex/endIndex 校正为它在原文中的真实字符区间。
     *
     * 做法：对原文和分片内容都去掉空白字符，得到两串“非空白序列”。分片按文档顺序在原文的非空白序列中
     * 前向查找（允许回看重叠窗口），找到后把命中的首尾非空白字符映射回原文下标。
     * 找不到时（表格重复表头、代码块被重排等极少数情况）保留原近似偏移，不阻断切分。
     */
    private void alignOffsetsToSource(String content, List<DocumentChunk> chunks) {
        if (content == null || content.isEmpty() || chunks.isEmpty()) {
            return;
        }

        StringBuilder normBuilder = new StringBuilder(content.length());
        int[] posMap = new int[content.length()];
        int normLen = 0;
        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if (!isSpace(c)) {
                normBuilder.append(c);
                posMap[normLen++] = i;
            }
        }
        String normText = normBuilder.toString();
        if (normLen == 0) {
            return;
        }

        int cursor = 0;
        for (DocumentChunk chunk : chunks) {
            String normChunk = normalizeNonSpace(chunk.getContent());
            if (normChunk.isEmpty()) {
                continue;
            }
            int hit = normText.indexOf(normChunk, Math.max(0, cursor - ALIGN_BACK_WINDOW));
            if (hit < 0) {
                hit = normText.indexOf(normChunk);
            }
            if (hit < 0) {
                continue;
            }
            chunk.setStartIndex(posMap[hit]);
            chunk.setEndIndex(posMap[hit + normChunk.length() - 1] + 1);
            cursor = hit + normChunk.length();
        }
    }

    private static String normalizeNonSpace(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (!isSpace(c)) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /** 与对齐时使用的“空白”口径保持一致（含全角空格与不换行空格）。 */
    private static boolean isSpace(char c) {
        return Character.isWhitespace(c) || c == '\u00A0' || c == '\u3000';
    }

    /**
     * 按 Markdown 标题分割文档
     */
    private List<Section> splitByHeadings(String content) {
        List<Section> sections = new ArrayList<>();

        Pattern headingPattern = Pattern.compile("^(#{1,6})\\s+(.+)$", Pattern.MULTILINE);
        Matcher matcher = headingPattern.matcher(content);

        int lastEnd = 0;
        String currentTitle = null;

        while (matcher.find()) {
            if (lastEnd < matcher.start()) {
                String sectionContent = content.substring(lastEnd, matcher.start()).trim();
                if (!sectionContent.isEmpty()) {
                    sections.add(new Section(currentTitle, sectionContent, lastEnd));
                }
            }
            currentTitle = matcher.group(2).trim();
            lastEnd = matcher.start();
        }

        if (lastEnd < content.length()) {
            String sectionContent = content.substring(lastEnd).trim();
            if (!sectionContent.isEmpty()) {
                sections.add(new Section(currentTitle, sectionContent, lastEnd));
            }
        }

        if (sections.isEmpty()) {
            sections.add(new Section(null, content, 0));
        }

        return sections;
    }

    /**
     * 丢弃只有标题、没有正文的章节，避免产生“空壳块”
     */
    private List<Section> dropTitleOnlySections(List<Section> sections) {
        List<Section> kept = new ArrayList<>();
        for (Section section : sections) {
            if (isTitleOnly(section.content)) {
                continue;
            }
            kept.add(section);
        }
        if (kept.isEmpty() && !sections.isEmpty()) {
            kept.add(sections.get(0));
        }
        return kept;
    }

    private boolean isTitleOnly(String text) {
        String[] lines = text.trim().split("\n", 2);
        return lines.length == 1 && lines[0].trim().startsWith("#");
    }

    /**
     * 对单个章节进行分片
     */
    private List<DocumentChunk> chunkSection(Section section, int startChunkIndex) {
        List<DocumentChunk> chunks = new ArrayList<>();
        String content = section.content;
        String title = section.title;

        List<String> units = splitIntoUnits(content);
        if (units.isEmpty()) {
            return chunks;
        }

        StringBuilder currentChunk = new StringBuilder();
        int currentTokens = 0;
        int currentStartIndex = section.startIndex;
        int chunkIndex = startChunkIndex;

        for (String unit : units) {
            int unitTokens = estimateTokens(unit);

            if (currentChunk.length() > 0 && currentTokens + unitTokens > chunkConfig.getMaxTokens()) {
                String chunkContent = currentChunk.toString().trim();
                chunks.add(buildChunk(chunkContent, currentStartIndex, chunkIndex++, title));

                String overlap = getOverlapText(chunkContent);
                currentChunk = new StringBuilder(overlap);
                currentTokens = estimateTokens(overlap);
                currentStartIndex = currentStartIndex + chunkContent.length() - overlap.length();
            }

            currentChunk.append(unit).append("\n\n");
            currentTokens += unitTokens;
        }

        if (currentChunk.length() > 0) {
            String chunkContent = currentChunk.toString().trim();
            if (!chunkContent.isEmpty()) {
                chunks.add(buildChunk(chunkContent, currentStartIndex, chunkIndex, title));
            }
        }

        return chunks;
    }

    private DocumentChunk buildChunk(String content, int startIndex, int chunkIndex, String title) {
        DocumentChunk chunk = new DocumentChunk(content, startIndex, startIndex + content.length(), chunkIndex);
        chunk.setTitle(title);
        return chunk;
    }

    /**
     * 把章节内容拆成可聚合的单元：段落优先，超长段落按行切（表格重复表头）
     */
    private List<String> splitIntoUnits(String content) {
        List<String> units = new ArrayList<>();
        for (String paragraph : splitByParagraphs(content)) {
            units.addAll(splitLongParagraph(paragraph));
        }
        return units;
    }

    /**
     * 超长段落按行切分；表格切分后每块重复表头
     */
    private List<String> splitLongParagraph(String paragraph) {
        int maxTokens = chunkConfig.getMaxTokens();
        int maxChars = chunkConfig.getMaxChars();

        if (estimateTokens(paragraph) <= maxTokens && (maxChars <= 0 || paragraph.length() <= maxChars)) {
            List<String> single = new ArrayList<>();
            single.add(paragraph);
            return single;
        }

        String[] lines = paragraph.split("\n");
        boolean isTable = paragraph.trim().startsWith("|") && lines.length > 2;
        String header = "";
        int startLine = 0;
        if (isTable) {
            header = lines[0] + "\n" + lines[1] + "\n";
            startLine = 2;
        }

        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder(header);
        int currentTokens = estimateTokens(header);

        for (int i = startLine; i < lines.length; i++) {
            String line = lines[i];
            int lineTokens = estimateTokens(line);
            boolean overTokens = currentTokens + lineTokens > maxTokens;
            boolean overChars = maxChars > 0 && current.length() + line.length() > maxChars;
            if (current.length() > header.length() && (overTokens || overChars)) {
                parts.add(current.toString().trim());
                current = new StringBuilder(header);
                currentTokens = estimateTokens(header);
            }
            current.append(line).append("\n");
            currentTokens += lineTokens;
        }

        if (current.length() > header.length()) {
            parts.add(current.toString().trim());
        }

        if (parts.isEmpty()) {
            parts.add(paragraph);
        }
        return parts;
    }

    /**
     * 合并过小的分片：优先并入前一块，其次并入后一块，前提是不超过 token 上限
     */
    private List<DocumentChunk> mergeSmallChunks(List<DocumentChunk> chunks) {
        if (chunks.size() <= 1) {
            return chunks;
        }

        List<DocumentChunk> merged = new ArrayList<>();
        for (DocumentChunk chunk : chunks) {
            boolean tooSmall = chunk.getContent().length() < chunkConfig.getMinChars();
            if (tooSmall && !merged.isEmpty()) {
                DocumentChunk prev = merged.get(merged.size() - 1);
                String combined = prev.getContent() + "\n\n" + chunk.getContent();
                if (estimateTokens(combined) <= chunkConfig.getMaxTokens()) {
                    prev.setContent(combined);
                    prev.setEndIndex(Math.max(prev.getEndIndex(), chunk.getEndIndex()));
                    continue;
                }
            }
            merged.add(chunk);
        }
        return merged;
    }

    /**
     * 近似 token 计数：中文 1 字 ≈ 1 token，其他字符 4 个 ≈ 1 token
     */
    public static int estimateTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        int cjk = 0;
        int other = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 0x4E00 && c <= 0x9FFF) {
                cjk++;
            } else {
                other++;
            }
        }
        return cjk + (int) Math.ceil(other / 4.0);
    }

    /**
     * 按段落分割文本
     */
    private List<String> splitByParagraphs(String content) {
        List<String> paragraphs = new ArrayList<>();

        String[] parts = content.split("\n\n+");
        for (String part : parts) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                paragraphs.add(trimmed);
            }
        }

        return paragraphs;
    }

    /**
     * 获取重叠文本
     * 从文本末尾提取指定长度的内容作为下一个分片的开头
     */
    private String getOverlapText(String text) {
        int overlapSize = Math.min(chunkConfig.getOverlapTokens(), text.length());
        if (overlapSize <= 0) {
            return "";
        }

        String overlap = text.substring(text.length() - overlapSize);

        int lastSentenceEnd = Math.max(
            overlap.lastIndexOf('。'),
            Math.max(overlap.lastIndexOf('？'), overlap.lastIndexOf('！'))
        );

        if (lastSentenceEnd > overlapSize / 2) {
            return overlap.substring(lastSentenceEnd + 1).trim();
        }

        return overlap.trim();
    }

    /**
     * 章节数据类
     */
    private static class Section {
        String title;
        String content;
        int startIndex;

        Section(String title, String content, int startIndex) {
            this.title = title;
            this.content = content;
            this.startIndex = startIndex;
        }
    }
}
