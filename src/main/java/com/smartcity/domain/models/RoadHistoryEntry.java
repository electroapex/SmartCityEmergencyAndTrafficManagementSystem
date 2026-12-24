package com.smartcity.domain.models;

import com.smartcity.common.utilities.DomainValidation;
import com.smartcity.domain.enums.RoadEvent;

import java.time.Instant;
import java.util.Objects;

/**
 * Persisted audit record for a road creation, closure, reopening, update or removal.
 */
public record RoadHistoryEntry(
        String entryId,
        String roadId,
        RoadEvent event,
        Instant occurredAt,
        String note) {

    public RoadHistoryEntry {
        entryId = DomainValidation.requireIdentifier(entryId, "entryId");
        roadId = DomainValidation.requireIdentifier(roadId, "roadId");
        event = Objects.requireNonNull(event, "event");
        occurredAt = Objects.requireNonNull(occurredAt, "occurredAt");
        note = note == null ? "" : note.trim();
    }
}
