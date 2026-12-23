package com.smartcity.services;

import com.smartcity.common.utilities.SequentialIds;
import com.smartcity.domain.enums.TrafficPhase;
import com.smartcity.domain.models.TrafficSignal;
import com.smartcity.domain.models.TrafficTiming;
import com.smartcity.persistence.repositories.TrafficSignalRepository;

import java.util.List;
import java.util.Objects;

/**
 * Traffic signal registration and lookup.
 */
public final class TrafficSignalService {

    private final TrafficSignalRepository repository;

    public TrafficSignalService(TrafficSignalRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    public TrafficSignal register(
            String location,
            TrafficPhase phase,
            int vehicleCount,
            long waitingTimeSeconds,
            TrafficTiming timing) {
        String id = SequentialIds.next(
                "S", repository.findAll().stream().map(TrafficSignal::signalId).toList(), 3);
        return repository.save(new TrafficSignal(
                id, location, phase, vehicleCount, waitingTimeSeconds, timing));
    }

    public List<TrafficSignal> findAll() {
        return repository.findAll();
    }
}
