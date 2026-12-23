package com.smartcity.persistence.repositories;

import com.smartcity.domain.enums.TrafficPhase;
import com.smartcity.domain.models.TrafficSignal;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.StorageLayout;

import java.util.List;
import java.util.Objects;

public final class JsonTrafficSignalRepository
        extends AbstractJsonRepository<TrafficSignal>
        implements TrafficSignalRepository {

    public JsonTrafficSignalRepository(JsonFileStore fileStore, StorageLayout layout) {
        super(new JsonCollectionStore<>(
                fileStore,
                layout.signalsFile(),
                TrafficSignal.class,
                TrafficSignal::signalId));
    }

    @Override
    public List<TrafficSignal> findByPhase(TrafficPhase phase) {
        Objects.requireNonNull(phase, "phase");
        return findAllMatching(signal -> signal.currentPhase() == phase);
    }
}
