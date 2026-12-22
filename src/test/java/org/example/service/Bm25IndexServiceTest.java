package org.example.service;

import com.google.gson.JsonParser;
import org.example.config.DocumentChunkConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.util.ReflectionTestUtils.setField;

class Bm25IndexServiceTest {
    @TempDir Path dir;

    private Bm25IndexService service() {
        var config = new DocumentChunkConfig();
        config.setMaxTokens(512);
        config.setOverlapTokens(64);
        config.setMinChars(10);
        config.setMaxChars(4000);
        var chunks = new DocumentChunkService();
        setField(chunks, "chunkConfig", config);
        var service = new Bm25IndexService();
        setField(service, "docsDir", dir.toString());
        setField(service, "chunkService", chunks);
        return service;
    }

    @Test void indexesNestedSupportedFilesAndPreservesReferences() throws Exception {
        var docs = Files.createDirectory(dir.resolve("docs"));
        Files.writeString(docs.resolve("pool.md"), "Check hikariwait on the affected instance.");
        Files.writeString(dir.resolve("cache.txt"), "Check redisqueue and the connection count.");
        Files.writeString(dir.resolve("ignored.csv"), "hikariwait redisqueue secret");
        Files.write(dir.resolve("damaged.txt"), new byte[]{(byte) 0xc3, 0x28});
        var service = service();
        assertThat(service.size()).isEqualTo(2);
        var hits = service.searchTopN("hikariwait", 3);
        assertThat(hits).singleElement().satisfies(hit -> {
            assertThat(hit.getRef()).isEqualTo("pool.md#0");
            assertThat(hit.getContent()).contains("hikariwait");
            assertThat(hit.getKeywordScore()).isPositive();
            var meta = JsonParser.parseString(hit.getMetadata()).getAsJsonObject();
            assertThat(meta.get("_file_name").getAsString()).isEqualTo("pool.md");
            assertThat(meta.get("chunkIndex").getAsInt()).isZero();
            assertThat(meta.get("endIndex").getAsInt()).isGreaterThan(meta.get("startIndex").getAsInt());
        });
        assertThat(service.searchTopN("redisqueue", 1)).extracting(VectorSearchService.SearchResult::getRef)
                .containsExactly("cache.txt#0");
        assertThat(service.searchTopN("secret", 3)).isEmpty();
    }

    @Test void missingDirectoryCanBeRetriedWithoutCachingFailure() throws Exception {
        var service = service();
        Path missing = dir.resolve("missing");
        setField(service, "docsDir", missing.toString());
        assertThatThrownBy(service::ensureBuilt).hasCauseInstanceOf(java.nio.file.NoSuchFileException.class);
        Files.createDirectory(missing);
        assertThat(service.size()).isZero();
        assertThat(service.searchTopN("test", 1)).isEmpty();
    }
}
