package com.smartcity.persistence.repositories;

import com.smartcity.domain.models.TrafficOptimizationRecord;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.StorageLayout;

public final class JsonTrafficOptimizationRepository
        extends AbstractJsonRepository<TrafficOptimizationRecord>
        implements TrafficOptimizationRepository {

    public JsonTrafficOptimizationRepository(JsonFileStore fileStore, StorageLayout layout) {
        super(new JsonCollectionStore<>(
                fileStore,
                layout.trafficOptimizationsFile(),
                TrafficOptimizationRecord.class,
                TrafficOptimizationRecord::runId));
    }
}
