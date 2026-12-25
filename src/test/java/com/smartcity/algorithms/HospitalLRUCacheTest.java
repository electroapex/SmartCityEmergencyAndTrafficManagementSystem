package com.smartcity.algorithms;

import com.smartcity.domain.models.CacheStatistics;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HospitalLRUCacheTest {

    /** Key with forced hash collisions to verify separate-chaining buckets. */
    private record CollidingKey(String id) {
        @Override
        public int hashCode() {
            return 42;
        }
    }

    @Test
    void rejectsNonPositiveCapacity() {
        assertThrows(IllegalArgumentException.class, () -> new HospitalLRUCache<>(0));
        assertThrows(IllegalArgumentException.class, () -> new HospitalLRUCache<>(-3));
    }

    @Test
    void emptyAndSingleElementCache() {
        HospitalLRUCache<String, String> cache = new HospitalLRUCache<>(1);

        assertTrue(cache.isEmpty());
        assertEquals(0, cache.size());
        assertEquals(Optional.empty(), cache.get("H001"));
        assertEquals(1L, cache.statistics().misses());
        assertTrue(cache.verifyInvariants());

        cache.put("H001", "General");
        assertFalse(cache.isEmpty());
        assertEquals(1, cache.size());
        assertEquals(Optional.of("General"), cache.get("H001"));
        assertEquals(1L, cache.statistics().hits());
        assertTrue(cache.verifyInvariants());

        cache.put("H002", "Central");
        assertEquals(1, cache.size());
        assertFalse(cache.contains("H001"));
        assertTrue(cache.contains("H002"));
        assertEquals(1L, cache.statistics().evictions());
        assertTrue(cache.verifyInvariants());
    }

    @Test
    void recencyUpdateAndLruEviction() {
        HospitalLRUCache<String, String> cache = new HospitalLRUCache<>(3);
        cache.put("H001", "A");
        cache.put("H002", "B");
        cache.put("H003", "C");
        assertEquals(List.of("H003", "H002", "H001"), cache.keysMostRecentFirst());

        // Access H001 -> moves to MRU head; H002 becomes LRU tail
        assertEquals(Optional.of("A"), cache.get("H001"));
        assertEquals(List.of("H001", "H003", "H002"), cache.keysMostRecentFirst());

        // Insert H004 -> evicts H002
        cache.put("H004", "D");
        assertFalse(cache.contains("H002"));
        assertEquals(List.of("H004", "H001", "H003"), cache.keysMostRecentFirst());

        // Update H003 -> moves to head without eviction
        cache.put("H003", "C-updated");
        assertEquals(Optional.of("C-updated"), cache.get("H003"));
        assertEquals(List.of("H003", "H004", "H001"), cache.keysMostRecentFirst());
        assertEquals(1L, cache.statistics().evictions());
        assertTrue(cache.verifyInvariants());
    }

    @Test
    void handlesRemoveClearAndResize() {
        HospitalLRUCache<String, String> cache = new HospitalLRUCache<>(4);
        cache.put("H001", "A");
        cache.put("H002", "B");
        cache.put("H003", "C");

        assertEquals(Optional.of("B"), cache.remove("H002"));
        assertEquals(Optional.empty(), cache.remove("H002"));
        assertEquals(List.of("H003", "H001"), cache.keysMostRecentFirst());
        assertTrue(cache.verifyInvariants());

        cache.setCapacity(1);
        assertEquals(1, cache.size());
        assertEquals(List.of("H003"), cache.keysMostRecentFirst());
        assertTrue(cache.verifyInvariants());

        cache.clear();
        assertTrue(cache.isEmpty());
        assertTrue(cache.verifyInvariants());
    }

    @Test
    void handlesHashCollisionsCorrectly() {
        HospitalLRUCache<CollidingKey, Integer> cache = new HospitalLRUCache<>(5);
        for (int i = 0; i < 5; i++) {
            cache.put(new CollidingKey("K" + i), i);
        }
        assertTrue(cache.verifyInvariants());
        assertEquals(Optional.of(2), cache.get(new CollidingKey("K2")));
        assertEquals(Optional.of(0), cache.remove(new CollidingKey("K0")));
        assertFalse(cache.contains(new CollidingKey("K0")));
        assertTrue(cache.verifyInvariants());
    }

    @Test
    void handlesLargeDatasetAndTracksAccurateStatistics() {
        int capacity = 128;
        HospitalLRUCache<Integer, Integer> cache = new HospitalLRUCache<>(capacity);
        for (int i = 0; i < 500; i++) {
            cache.put(i, i * 10);
        }
        assertEquals(capacity, cache.size());
        assertEquals(500 - capacity, cache.statistics().evictions());
        assertTrue(cache.verifyInvariants());

        // Most recent key hits, oldest evicted key misses
        assertEquals(Optional.of(4990), cache.get(499));
        assertEquals(Optional.empty(), cache.get(0));
        CacheStatistics stats = cache.statistics();
        assertEquals(1L, stats.hits());
        assertEquals(1L, stats.misses());
        assertEquals(0.5, stats.hitRatio(), 1e-9);
    }
}
