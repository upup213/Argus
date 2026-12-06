package org.example.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * BM25 轻量分词器（无第三方依赖、可复现）。
 *
 * 规则：
 * - 英文/数字：小写化后取连续 [a-z0-9_] 且长度 >= 2 的词，去掉常见英文停用词；
 * - 中文（CJK）：按连续汉字段生成 **bigram**（如“磁盘”→“磁盘”），单字段落补一个 unigram；
 *   bigram 既能保留词序信息，又不需要词典分词，召回稳定。
 *
 * 目的：让 `inode`、`Too many connections`、`ap-guangzhou` 这类关键词能被准确召回，
 * 补单路向量在“命令/参数/英文术语”上的短板。
 */
public final class Bm25Analyzer {

    private static final Set<String> STOP = Set.of(
            "the", "a", "an", "of", "to", "and", "or", "is", "are", "was", "were",
            "in", "on", "at", "for", "with", "by", "from", "as", "be", "this", "that",
            "it", "its", "we", "you", "not", "do", "does", "if", "then", "than");

    private static final Pattern WORD = Pattern.compile("[a-z0-9_]{2,}");

    private Bm25Analyzer() {
    }

    public static List<String> tokenize(String text) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return out;
        }
        String lower = text.toLowerCase();

        Matcher m = WORD.matcher(lower);
        while (m.find()) {
            String w = m.group();
            if (!STOP.contains(w)) {
                out.add(w);
            }
        }

        int n = lower.length();
        int i = 0;
        while (i < n) {
            char c = lower.charAt(i);
            if (isCjk(c)) {
                int j = i;
                while (j < n && isCjk(lower.charAt(j))) {
                    j++;
                }
                for (int k = i; k + 1 < j; k++) {
                    out.add(lower.substring(k, k + 2));
                }
                if (j - i == 1) {
                    out.add(lower.substring(i, j));
                }
                i = j;
            } else {
                i++;
            }
        }
        return out;
    }

    private static boolean isCjk(char c) {
        return c >= 0x4E00 && c <= 0x9FFF;
    }
}
