package org.example.agent.aiops;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 阶段 2：Planner 结构化计划解析。
 */
class AiOpsPlanParserTest {

    private final AiOpsPlanParser parser = new AiOpsPlanParser(new ObjectMapper());

    @Test
    void parsesExpectedToolsAndKeyArguments() {
        String text = """
                ```json
                {"decision":"EXECUTE","step":"查询 Prometheus 告警","expectedTools":["queryPrometheusAlerts"],"arguments":{"region":"ap-guangzhou","logTopic":"app-log","instance":"10.0.0.1","timeRange":"近1小时"}}
                ```
                """;

        Optional<AiOpsPlan> plan = parser.parse(text);

        assertThat(plan).isPresent();
        assertThat(plan.get().expectedTools()).containsExactly("queryPrometheusAlerts");
        assertThat(plan.get().arguments())
                .containsEntry("region", "ap-guangzhou")
                .containsEntry("logTopic", "app-log")
                .containsEntry("instance", "10.0.0.1")
                .containsEntry("timeRange", "近1小时");
    }

    @Test
    void ignoresMarkdownReport() {
        assertThat(parser.parse("# 告警分析报告\n\n## 结论\n已完成")).isEmpty();
    }
}
