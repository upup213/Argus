package org.example.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class Bm25AnalyzerTest {

    @Test
    void tokenize_mixedChineseAndEnglish() {
        List<String> tokens = Bm25Analyzer.tokenize("查看 Inode 使用情况 df -i");

        // 英文/数字词（>=2）
        assertThat(tokens).contains("inode", "df");
        // 中文 bigram
        assertThat(tokens).contains("查看", "使用", "用情", "情况");
        // 单字符英文被丢弃
        assertThat(tokens).doesNotContain("i");
    }

    @Test
    void tokenize_keepsEnglishPhraseWords() {
        List<String> tokens = Bm25Analyzer.tokenize("too many connections, no space left");

        assertThat(tokens).contains("too", "many", "connections", "space", "left");
        // 停用词 "no" 不在停用表里但长度 2，应保留
        assertThat(tokens).contains("no");
    }

    @Test
    void tokenize_blankReturnsEmpty() {
        assertThat(Bm25Analyzer.tokenize("")).isEmpty();
        assertThat(Bm25Analyzer.tokenize(null)).isEmpty();
    }
}
