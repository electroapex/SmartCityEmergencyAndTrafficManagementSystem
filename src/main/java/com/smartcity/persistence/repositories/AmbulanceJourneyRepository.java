package com.smartcity.persistence.repositories;

import com.smartcity.domain.enums.JourneyStatus;
import com.smartcity.domain.models.AmbulanceJourney;

import java.util.List;

/**
 * Persistence contract for ambulance journeys.
 */
public interface AmbulanceJourneyRepository extends Repository<AmbulanceJourney, String> {

    List<AmbulanceJourney> findByStatus(JourneyStatus status);

    List<AmbulanceJourney> findByEmergencyCallId(String emergencyCallId);
}
