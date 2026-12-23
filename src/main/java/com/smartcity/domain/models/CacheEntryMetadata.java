package com.smartcity.domain.models;

import com.smartcity.common.utilities.DomainValidation;

import java.time.Instant;
import java.util.Objects;

/**
 * Metadata for one entry in the hospital LRU cache.
 *
 * <p>This is descriptive state only. The cache itself (custom HashMap plus
 * doubly linked list) is implemented in a later phase.</p>
 */
public record CacheEntryMetadata(
        String key,
        Instant createdAt,
        Instant lastAccessedAt,
        int accessCount) {

    public CacheEntryMetadata {
        key = DomainValidation.requireText(key, "key");
        createdAt = DomainValidation.requireTimestamp(createdAt, "createdAt");
        lastAccessedAt = DomainValidation.requireTimestamp(lastAccessedAt, "lastAccessedAt");
        if (lastAccessedAt.isBefore(createdAt)) {
            throw new IllegalArgumentException("lastAccessedAt must not be before createdAt");
        }
        accessCount = DomainValidation.requirePositive(accessCount, "accessCount");
    }

    public CacheEntryMetadata accessedAt(Instant timestamp) {
        Instant accessedAt = Objects.requireNonNull(timestamp, "timestamp");
        if (accessedAt.isBefore(createdAt)) {
            throw new IllegalArgumentException("access timestamp must not be before createdAt");
        }
        return new CacheEntryMetadata(key, createdAt, accessedAt, accessCount + 1);
    }
}
