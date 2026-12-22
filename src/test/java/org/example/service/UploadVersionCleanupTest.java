package org.example.service;

import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.example.config.MilvusProperties;
import org.example.repository.VectorRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UploadVersionCleanupTest {
    @TempDir Path temp;
    private final VectorRepository repo=mock(VectorRepository.class);

    @Test void oldAndFailedAttemptsAreReclaimedAfterReadersAndWritersExit() throws Exception {
        var store=open();
        try {
            var old=publish(store);
            String live;
            var writing=store.beginWrite();
            try (var read=store.beginRead()) {
                assertEquals(java.util.List.of(old),read.visibility().activeSources());
                live=publish(store);
                clean(store).clean();
                verifyNoInteractions(repo);
            }
            clean(store).clean();
            verify(repo).deleteUploadVersion("biz",old);
            store.endWrite(writing);
            store.close();
            store=open();
            clean(store).clean();
            verify(repo).deleteUploadVersion("biz",writing);
            verify(repo,never()).deleteUploadVersion("biz",live);
            verifyNoMoreInteractions(repo);
        } finally { store.close(); }
    }

    @Test void failedDeleteRemainsEligibleAndYoungAttemptIsRetained() throws Exception {
        var store=open();
        try {
            String abandoned=store.beginWrite();
            store.endWrite(abandoned);
            var early=new UploadVersionCleanup(store,repo,"biz",true,Duration.ofDays(30),Clock.systemUTC());
            early.clean();
            verifyNoInteractions(repo);
            doThrow(new IllegalStateException()).doNothing().when(repo).deleteUploadVersion("biz",abandoned);
            clean(store).clean();
            clean(store).clean();
            clean(store).clean();
            verify(repo,times(2)).deleteUploadVersion("biz",abandoned);
        } finally { store.close(); }
    }

    private String publish(UploadVersions store) throws Exception {
        var job=store.stage("fixture.md",new ByteArrayInputStream(new byte[]{1}));
        var source=store.beginWrite();
        assertTrue(store.publish(job.name(),job.taskId(),source));
        store.endWrite(source);
        return source;
    }

    private UploadVersions open() throws Exception {
        var store=new UploadVersions(temp.resolve("versions").toString(),temp.resolve("legacy").toString(),new MilvusProperties());
        store.open();
        return store;
    }

    private UploadVersionCleanup clean(UploadVersions store) {
        return new UploadVersionCleanup(store,repo,"biz",true,Duration.ZERO,
                Clock.fixed(Instant.parse("2090-01-01T00:00:00Z"),ZoneOffset.UTC));
    }
}
