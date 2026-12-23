package com.smartcity.persistence.repositories;

import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.RoadStatus;
import com.smartcity.domain.models.Road;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.StorageLayout;

import java.util.List;
import java.util.Objects;

public final class JsonRoadRepository
        extends AbstractJsonRepository<Road>
        implements RoadRepository {

    public JsonRoadRepository(JsonFileStore fileStore, StorageLayout layout) {
        super(new JsonCollectionStore<>(
                fileStore,
                layout.roadsFile(),
                Road.class,
                Road::roadId));
    }

    @Override
    public List<Road> findByStatus(RoadStatus status) {
        Objects.requireNonNull(status, "status");
        return findAllMatching(road -> road.status() == status);
    }

    @Override
    public List<Road> findByArea(CityArea area) {
        Objects.requireNonNull(area, "area");
        return findAllMatching(road -> road.startArea() == area || road.endArea() == area);
    }
}
