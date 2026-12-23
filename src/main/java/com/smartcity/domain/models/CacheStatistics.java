package com.smartcity.domain.models;

/**
 * Hit/miss counters for the hospital LRU cache.
 */
public record CacheStatistics(
        int capacity,
        int size,
        long hits,
        long misses,
        long evictions) {

    public CacheStatistics {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        if (size < 0 || size > capacity) {
            throw new IllegalArgumentException(
                    "size must be between 0 and capacity (" + size + " for capacity " + capacity + ")");
        }
        if (hits < 0 || misses < 0 || evictions < 0) {
            throw new IllegalArgumentException("hits, misses and evictions must not be negative");
        }
    }

    public long requests() {
        return hits + misses;
    }

    public double hitRatio() {
        long requests = requests();
        return requests == 0 ? 0 : (double) hits / requests;
    }

    public double missRatio() {
        long requests = requests();
        return requests == 0 ? 0 : (double) misses / requests;
    }
}
