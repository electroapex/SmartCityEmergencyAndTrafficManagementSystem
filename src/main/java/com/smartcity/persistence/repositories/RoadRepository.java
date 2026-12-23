package com.smartcity.persistence.repositories;

import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.RoadStatus;
import com.smartcity.domain.models.Road;

import java.util.List;

/**
 * Persistence contract for road segments.
 */
public interface RoadRepository extends Repository<Road, String> {

    List<Road> findByStatus(RoadStatus status);

    List<Road> findByArea(CityArea area);
}
