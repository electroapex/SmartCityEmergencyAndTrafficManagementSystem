package com.smartcity.persistence.repositories;

import com.smartcity.domain.enums.RoadEvent;
import com.smartcity.domain.models.RoadHistoryEntry;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.StorageLayout;

import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class JsonRoadHistoryRepository
        extends AbstractJsonRepository<RoadHistoryEntry>
        implements RoadHistoryRepository {

    public JsonRoadHistoryRepository(JsonFileStore fileStore, StorageLayout layout) {
        super(new JsonCollectionStore<>(
                fileStore,
                layout.roadHistoryFile(),
                RoadHistoryEntry.class,
                RoadHistoryEntry::entryId));
    }

    @Override
    public List<RoadHistoryEntry> findByRoadId(String roadId) {
        Objects.requireNonNull(roadId, "roadId");
        return findAllMatching(entry -> entry.roadId().equals(roadId));
    }

    @Override
    public List<RoadHistoryEntry> findByEvents(List<RoadEvent> events) {
        Set<RoadEvent> selected = Set.copyOf(Objects.requireNonNull(events, "events"));
        return findAllMatching(entry -> selected.contains(entry.event()));
    }
}
