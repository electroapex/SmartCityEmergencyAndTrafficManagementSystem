package com.smartcity.persistence.repositories;

import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.models.Hospital;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.StorageLayout;

import java.util.List;
import java.util.Objects;

public final class JsonHospitalRepository
        extends AbstractJsonRepository<Hospital>
        implements HospitalRepository {

    public JsonHospitalRepository(JsonFileStore fileStore, StorageLayout layout) {
        super(new JsonCollectionStore<>(
                fileStore,
                layout.hospitalsFile(),
                Hospital.class,
                Hospital::hospitalId));
    }

    @Override
    public List<Hospital> findByArea(CityArea area) {
        Objects.requireNonNull(area, "area");
        return findAllMatching(hospital -> hospital.area() == area);
    }

    @Override
    public List<Hospital> findAcceptingPatients() {
        return findAllMatching(hospital ->
                hospital.status().acceptsPatients() && hospital.availableBeds() > 0);
    }
}
