package org.example.config;

import lombok.Getter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 文档分片配置（按 token 计数）。
 */
@Getter
@Configuration
@ConfigurationProperties(prefix = "document.chunk")
public class DocumentChunkConfig {

    /**
     * 每个分片的 token 上限（近似计数：中文 1 字 ≈ 1 token，英文 4 字符 ≈ 1 token）
     */
    private int maxTokens = 512;

    /**
     * 相邻分片之间的重叠 token 数
     */
    private int overlapTokens = 64;

    /**
     * 最小分片字符数，低于该值会尝试并入相邻分片
     */
    private int minChars = 60;

    /**
     * 字符兜底上限，防止超长代码块在 token 估算失真时失控；<=0 表示不启用
     */
    private int maxChars = 4000;

    public void setMaxTokens(int maxTokens) {
        this.maxTokens = maxTokens;
    }

    public void setOverlapTokens(int overlapTokens) {
        this.overlapTokens = overlapTokens;
    }

    public void setMinChars(int minChars) {
        this.minChars = minChars;
    }

    public void setMaxChars(int maxChars) {
        this.maxChars = maxChars;
    }
}
