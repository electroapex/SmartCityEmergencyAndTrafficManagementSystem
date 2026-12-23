package com.smartcity.persistence.repositories;

import com.smartcity.domain.enums.TrafficPhase;
import com.smartcity.domain.models.TrafficSignal;

import java.util.List;

/**
 * Persistence contract for traffic signals.
 */
public interface TrafficSignalRepository extends Repository<TrafficSignal, String> {

    List<TrafficSignal> findByPhase(TrafficPhase phase);
}
