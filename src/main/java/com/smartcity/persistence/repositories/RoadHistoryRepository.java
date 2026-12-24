package com.smartcity.persistence.repositories;

import com.smartcity.domain.enums.RoadEvent;
import com.smartcity.domain.models.RoadHistoryEntry;

import java.util.List;

/**
 * Persistence contract for road change and closure history.
 */
public interface RoadHistoryRepository extends Repository<RoadHistoryEntry, String> {

    List<RoadHistoryEntry> findByRoadId(String roadId);

    List<RoadHistoryEntry> findByEvents(List<RoadEvent> events);
}
