package org.example.eval;

import org.example.service.VectorIndexService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 评测前置：把 aiops-docs/ 下的 5 篇文档索引进当前 Milvus 集合。
 *
 * 运行：
 *   mvn -q -Dtest=IndexForEvalTest test
 * 需要 MILVUS_URI / MILVUS_TOKEN / MILVUS_DATABASE / DASHSCOPE_API_KEY。
 * 已存在的同 source 数据会先删后写（VectorIndexService 内置行为）。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@EnabledIfEnvironmentVariable(named = "DASHSCOPE_API_KEY", matches = ".+")
class IndexForEvalTest {

    @Autowired
    private VectorIndexService vectorIndexService;

    @Test
    void indexAiopsDocs() {
        VectorIndexService.IndexingResult result = vectorIndexService.indexDirectory("aiops-docs");
        System.out.printf("索引完成：目录=%s 文件数=%d 成功=%d 失败=%d%n",
                result.getDirectoryPath(), result.getTotalFiles(),
                result.getSuccessCount(), result.getFailCount());
        if (result.getFailCount() > 0) {
            System.out.println("失败明细：" + result.getFailedFiles());
        }
    }
}
