package com.smartcity.persistence.repositories;

import com.smartcity.domain.enums.JourneyStatus;
import com.smartcity.domain.models.AmbulanceJourney;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.StorageLayout;

import java.util.List;
import java.util.Objects;

public final class JsonAmbulanceJourneyRepository
        extends AbstractJsonRepository<AmbulanceJourney>
        implements AmbulanceJourneyRepository {

    public JsonAmbulanceJourneyRepository(JsonFileStore fileStore, StorageLayout layout) {
        super(new JsonCollectionStore<>(
                fileStore,
                layout.ambulanceJourneysFile(),
                AmbulanceJourney.class,
                AmbulanceJourney::journeyId));
    }

    @Override
    public List<AmbulanceJourney> findByStatus(JourneyStatus status) {
        Objects.requireNonNull(status, "status");
        return findAllMatching(journey -> journey.status() == status);
    }

    @Override
    public List<AmbulanceJourney> findByEmergencyCallId(String emergencyCallId) {
        Objects.requireNonNull(emergencyCallId, "emergencyCallId");
        return findAllMatching(journey -> journey.emergencyCallId().equals(emergencyCallId));
    }
}
