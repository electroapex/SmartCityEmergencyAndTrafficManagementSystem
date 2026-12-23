package com.smartcity.domain.models;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CacheMetadataTest {

    private static final Instant CREATED = Instant.parse("2026-12-23T12:00:00Z");

    @Test
    void entryMetadataTracksAccesses() {
        CacheEntryMetadata metadata = new CacheEntryMetadata("ROUTE:A:B", CREATED, CREATED, 1);

        CacheEntryMetadata accessed = metadata.accessedAt(CREATED.plusSeconds(5));

        assertEquals(2, accessed.accessCount());
        assertEquals(CREATED, accessed.createdAt());
        assertEquals(CREATED.plusSeconds(5), accessed.lastAccessedAt());
        assertEquals(1, metadata.accessCount());
    }

    @Test
    void entryMetadataRejectsInvalidState() {
        assertThrows(IllegalArgumentException.class,
                () -> new CacheEntryMetadata(" ", CREATED, CREATED, 1));
        assertThrows(IllegalArgumentException.class,
                () -> new CacheEntryMetadata("k", CREATED, CREATED.minusSeconds(1), 1));
        assertThrows(IllegalArgumentException.class,
                () -> new CacheEntryMetadata("k", CREATED, CREATED, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new CacheEntryMetadata("k", CREATED, CREATED, 1).accessedAt(CREATED.minusSeconds(1)));
    }

    @Test
    void statisticsComputesRatios() {
        CacheStatistics statistics = new CacheStatistics(128, 10, 30, 10, 2);

        assertEquals(40, statistics.requests());
        assertEquals(0.75, statistics.hitRatio(), 1.0e-9);
        assertEquals(0.25, statistics.missRatio(), 1.0e-9);

        CacheStatistics empty = new CacheStatistics(10, 0, 0, 0, 0);
        assertEquals(0.0, empty.hitRatio(), 1.0e-9);
        assertEquals(0.0, empty.missRatio(), 1.0e-9);
    }

    @Test
    void statisticsRejectsInvalidCounters() {
        assertThrows(IllegalArgumentException.class, () -> new CacheStatistics(0, 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new CacheStatistics(10, 11, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new CacheStatistics(10, -1, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new CacheStatistics(10, 0, -1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new CacheStatistics(10, 0, 0, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> new CacheStatistics(10, 0, 0, 0, -1));
    }
}
