package com.smartcity.persistence.repositories;

import com.smartcity.domain.models.ReroutingEvent;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.StorageLayout;

import java.util.List;
import java.util.Objects;

public final class JsonReroutingHistoryRepository
        extends AbstractJsonRepository<ReroutingEvent>
        implements ReroutingHistoryRepository {

    public JsonReroutingHistoryRepository(JsonFileStore fileStore, StorageLayout layout) {
        super(new JsonCollectionStore<>(
                fileStore,
                layout.reroutingHistoryFile(),
                ReroutingEvent.class,
                ReroutingEvent::eventId));
    }

    @Override
    public List<ReroutingEvent> findByJourneyId(String journeyId) {
        Objects.requireNonNull(journeyId, "journeyId");
        return findAllMatching(event -> event.journeyId().equals(journeyId));
    }

    @Override
    public List<ReroutingEvent> findByRoadId(String roadId) {
        Objects.requireNonNull(roadId, "roadId");
        return findAllMatching(event -> event.responsibleRoadId().equals(roadId));
    }
}
