package com.smartcity.persistence.repositories;

import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.models.Hospital;

import java.util.List;

/**
 * Persistence contract for hospitals.
 */
public interface HospitalRepository extends Repository<Hospital, String> {

    List<Hospital> findByArea(CityArea area);

    List<Hospital> findAcceptingPatients();
}
