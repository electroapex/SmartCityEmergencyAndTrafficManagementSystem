package com.smartcity.services;

import com.smartcity.common.exceptions.EntityNotFoundException;
import com.smartcity.common.utilities.SequentialIds;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.RoadStatus;
import com.smartcity.domain.models.Road;
import com.smartcity.persistence.repositories.RoadRepository;

import java.util.List;
import java.util.Objects;

/**
 * Road registration and status changes.
 */
public final class RoadService {

    private final RoadRepository repository;

    public RoadService(RoadRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    public Road add(
            CityArea from,
            CityArea to,
            double distanceKm,
            int travelTimeMinutes,
            boolean oneWay,
            Double trafficWeight) {
        String id = SequentialIds.next(
                "R", repository.findAll().stream().map(Road::roadId).toList(), 3);
        Road road = new Road(
                id, from, to, distanceKm, travelTimeMinutes,
                RoadStatus.OPEN, trafficWeight, oneWay);
        return repository.save(road);
    }

    public List<Road> findAll() {
        return repository.findAll();
    }

    public Road close(String id) {
        return repository.update(require(id).withStatus(RoadStatus.CLOSED));
    }

    public Road reopen(String id) {
        return repository.update(require(id).withStatus(RoadStatus.OPEN));
    }

    private Road require(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Road '" + id + "' was not found."));
    }
}
