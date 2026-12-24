package com.smartcity.persistence.repositories;

import com.smartcity.domain.models.ReroutingEvent;

import java.util.List;

/**
 * Persistence contract for automatic rerouting history.
 */
public interface ReroutingHistoryRepository extends Repository<ReroutingEvent, String> {

    List<ReroutingEvent> findByJourneyId(String journeyId);

    List<ReroutingEvent> findByRoadId(String roadId);
}
