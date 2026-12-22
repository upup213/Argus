package org.example.service;

import org.example.config.MilvusProperties;
import org.example.repository.VectorRepository;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;

@Component
public class UploadVersionCleanup {
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger(UploadVersionCleanup.class);
    private final UploadVersions versions;
    private final VectorRepository vectors;
    private final String collection;
    private final boolean enabled;
    private final Duration minimumAge;
    private final Clock clock;

    @org.springframework.beans.factory.annotation.Autowired
    public UploadVersionCleanup(UploadVersions versions,VectorRepository vectors,MilvusProperties properties,
                                @Value("${argus.upload-versions.cleanup-enabled:false}") boolean enabled,
                                @Value("${argus.upload-versions.cleanup-minimum-age:PT24H}") Duration minimumAge) {
        this(versions,vectors,properties.getCollectionName(),enabled,minimumAge,Clock.systemUTC());
    }

    UploadVersionCleanup(UploadVersions versions,VectorRepository vectors,String collection,
                         boolean enabled,Duration minimumAge,Clock clock) {
        if (minimumAge.isNegative()) throw new IllegalArgumentException("Cleanup minimum age cannot be negative");
        this.versions=versions;
        this.vectors=vectors;
        this.collection=collection;
        this.enabled=enabled;
        this.minimumAge=minimumAge;
        this.clock=clock;
    }

    @Scheduled(fixedDelayString="${argus.upload-versions.cleanup-delay-ms:600000}",initialDelayString="${argus.upload-versions.cleanup-delay-ms:600000}")
    public synchronized void clean() {
        if (!enabled || !versions.enabled()) return;
        try {
            for (String source:versions.reclaimable(clock.instant().minus(minimumAge),50)) {
                try {
                    vectors.deleteUploadVersion(collection,source);
                    versions.reclaimed(source);
                } catch (IOException | RuntimeException unavailable) {
                    LOG.warn("Deferred removal of obsolete upload vectors ({})",unavailable.getClass().getSimpleName());
                }
            }
        } catch (IOException unavailable) {
            LOG.warn("Unable to read upload cleanup markers",unavailable);
        }
    }
}
