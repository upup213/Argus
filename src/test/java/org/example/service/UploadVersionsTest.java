package org.example.service;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import org.example.config.MilvusProperties;
import org.example.dto.DocumentChunk;
import org.example.repository.VectorRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UploadVersionsTest {
    @TempDir Path temp;

    @Test void partialBatchNeverPublishesAndRestartRecoversPendingDraft() throws Exception {
        var props=new MilvusProperties();
        var vectors=mock(VectorRepository.class);
        var embedding=mock(VectorEmbeddingService.class);
        var chunks=mock(DocumentChunkService.class);
        when(embedding.generateEmbeddings(anyList())).thenAnswer(call ->
                ((List<?>)call.getArgument(0)).stream().map(text -> List.of(1f)).toList());
        when(chunks.chunkDocument(anyString(),anyString())).thenAnswer(call ->
                List.of(chunk(call.getArgument(0)+" first"),chunk(call.getArgument(0)+" second")));
        String oldSource;
        UploadVersions.Job pending;
        try (var context=new Fixture(temp,props)) {
            var store=context.store;
            var service=service(store,props,vectors,embedding,chunks);
            var initial=store.stage("notes.md",text("old"));
            when(vectors.insertBatch(eq("biz"),anyList())).thenReturn(1L);
            service.indexUpload(initial.name(),initial.taskId());
            oldSource=store.visibility().activeSources().get(0);
            pending=store.stage("notes.md",text("new"));
            when(vectors.insertBatch(eq("biz"),anyList())).thenAnswer(call -> {
                assertEquals(List.of(oldSource),store.visibility().activeSources());
                return 1L;
            }).thenReturn(0L);
            assertThrows(IllegalStateException.class,() -> service.indexUpload(pending.name(),pending.taskId()));
            assertEquals(List.of(oldSource),store.visibility().activeSources());
            verify(vectors,never()).deleteBySource(anyString(),anyString());
        }
        try (var context=new Fixture(temp,props)) {
            var store=context.store;
            assertEquals(List.of(pending),store.jobs());
            assertEquals(List.of(oldSource),store.visibility().activeSources());
            var service=service(store,props,vectors,embedding,chunks);
            when(vectors.insertBatch(eq("biz"),anyList())).thenReturn(1L);
            service.indexUpload(pending.name(),pending.taskId());
            assertEquals("SUCCESS",store.jobs().get(0).status());
            assertEquals(1,store.visibility().activeSources().size());
            assertNotEquals(oldSource,store.visibility().activeSources().get(0));
            assertEquals(List.of(temp.resolve("legacy/notes.md").toString().replace('\\','/')),
                    store.visibility().replacedLegacySources());
        }
    }

    @Test void lateCompletionCannotReplaceMoreRecentSubmission() throws Exception {
        try (var context=new Fixture(temp,new MilvusProperties())) {
            var store=context.store;
            var older=store.stage("notes.md",text("older"));
            var newer=store.stage("notes.md",text("newer"));
            assertFalse(store.publish(older.name(),older.taskId(),"invisible"));
            store.fail(older.name(),older.taskId());
            assertTrue(store.pending(newer.name(),newer.taskId()));
            assertTrue(store.visibility().activeSources().isEmpty());
        }
    }

    @Test void concurrentOwnerAndWrongCollectionAreRejected() throws Exception {
        var props=new MilvusProperties();
        try (var context=new Fixture(temp,props)) {
            assertThrows(java.nio.channels.OverlappingFileLockException.class,() -> new Fixture(temp,props));
        }
        props.setCollectionName("different");
        assertThrows(java.io.IOException.class,() -> new Fixture(temp,props));
    }

    private static VectorIndexService service(UploadVersions store,MilvusProperties props,VectorRepository repo,
                                              VectorEmbeddingService embed,DocumentChunkService chunks) {
        var service=new VectorIndexService();
        ReflectionTestUtils.setField(service,"uploadVersions",store);
        ReflectionTestUtils.setField(service,"milvusProperties",props);
        ReflectionTestUtils.setField(service,"vectorRepository",repo);
        ReflectionTestUtils.setField(service,"embeddingService",embed);
        ReflectionTestUtils.setField(service,"chunkService",chunks);
        ReflectionTestUtils.setField(service,"insertBatchSizeOverride",1);
        ReflectionTestUtils.setField(service,"uploadPath", "uploads");
        return service;
    }

    private static DocumentChunk chunk(String content) {
        var chunk=new DocumentChunk(); chunk.setContent(content); return chunk;
    }

    private static ByteArrayInputStream text(String s) { return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8)); }

    private static class Fixture implements AutoCloseable {
        final UploadVersions store;
        Fixture(Path temp,MilvusProperties props) throws Exception {
            store=new UploadVersions(temp.resolve("versions").toString(),temp.resolve("legacy").toString(),props);
            store.open();
        }
        public void close() throws Exception { store.close(); }
    }
}
