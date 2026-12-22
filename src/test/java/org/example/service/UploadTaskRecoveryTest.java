package org.example.service;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.Executor;
import org.example.config.MilvusProperties;
import org.example.dto.IndexTask;
import org.example.task.IndexTaskManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UploadTaskRecoveryTest {
    @TempDir Path directory;

    @Test void startupDispatchesLatestPendingVersionAndReturnsItsDurableStatus() throws Exception {
        var original=store();
        var abandoned=original.stage("same.md",body("superseded"));
        var pending=original.stage("same.md",body("latest"));
        original.close();
        var restored=store();
        try {
            var service=mock(VectorIndexService.class);
            doAnswer(call -> {
                assertEquals("latest",java.nio.file.Files.readString(restored.draft(pending.taskId())));
                assertTrue(restored.publish(pending.name(),pending.taskId(),"argus-upload-version/fixture"));
                return null;
            }).when(service).indexUpload(pending.name(),pending.taskId());
            var manager=manager(restored,service,Runnable::run);
            manager.restoreUploads();
            assertNull(manager.getTask(abandoned.taskId()));
            assertEquals(IndexTask.TaskStatus.SUCCESS,manager.getTask(pending.taskId()).getStatus());
            assertFalse(java.nio.file.Files.exists(restored.draft(pending.taskId())));
            var laterManager=manager(restored,service,Runnable::run);
            laterManager.restoreUploads();
            assertEquals(IndexTask.TaskStatus.SUCCESS,laterManager.getTask(pending.taskId()).getStatus());
            verify(service,times(1)).indexUpload(anyString(),anyString());
        } finally { restored.close(); }
    }

    @Test void aFullQueueKeepsTheRequestPendingForNextDispatch() throws Exception {
        var store=store();
        try {
            var pending=store.stage("notes.md",body("latest"));
            var service=mock(VectorIndexService.class);
            doThrow(new IllegalStateException()).when(service).indexUpload(pending.name(),pending.taskId());
            var manager=manager(store,service,task -> {throw new java.util.concurrent.RejectedExecutionException();});
            manager.submitUpload(pending);
            assertEquals(IndexTask.TaskStatus.PENDING,manager.getTask(pending.taskId()).getStatus());
            assertTrue(store.pending(pending.name(),pending.taskId()));
            ReflectionTestUtils.setField(manager,"indexExecutor",(Executor)Runnable::run);
            manager.dispatchPendingUploads();
            assertEquals(IndexTask.TaskStatus.FAILED,manager.getTask(pending.taskId()).getStatus());
            assertEquals("FAILED",store.jobs().get(0).status());
        } finally { store.close(); }
    }

    private UploadVersions store() throws Exception {
        var store=new UploadVersions(directory.resolve("versions").toString(),directory.resolve("legacy").toString(),new MilvusProperties());
        store.open();
        return store;
    }

    private static IndexTaskManager manager(UploadVersions store,VectorIndexService service,Executor executor) {
        var manager=new IndexTaskManager();
        ReflectionTestUtils.setField(manager,"uploadVersions",store);
        ReflectionTestUtils.setField(manager,"vectorIndexService",service);
        ReflectionTestUtils.setField(manager,"indexExecutor",executor);
        ReflectionTestUtils.setField(manager,"meterRegistry",new SimpleMeterRegistry());
        return manager;
    }

    private static ByteArrayInputStream body(String text) { return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)); }
}
