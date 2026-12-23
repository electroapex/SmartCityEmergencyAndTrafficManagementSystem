package com.smartcity.services;

import com.smartcity.common.utilities.SequentialIds;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.HospitalStatus;
import com.smartcity.domain.models.Hospital;
import com.smartcity.persistence.repositories.HospitalRepository;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Hospital registration and lookup.
 */
public final class HospitalService {

    private final HospitalRepository repository;

    public HospitalService(HospitalRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    public Hospital register(
            String name,
            CityArea area,
            int totalBeds,
            int emergencyCapacity,
            String contactNumber) {
        String id = SequentialIds.next(
                "H", repository.findAll().stream().map(Hospital::hospitalId).toList(), 3);
        Hospital hospital = new Hospital(
                id, name, area, totalBeds, totalBeds, emergencyCapacity,
                contactNumber, HospitalStatus.OPERATIONAL);
        return repository.save(hospital);
    }

    public List<Hospital> findAll() {
        return repository.findAll().stream()
                .sorted(Comparator.comparing(Hospital::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public List<Hospital> search(String query, CityArea area) {
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        return findAll().stream()
                .filter(hospital -> area == null || hospital.area() == area)
                .filter(hospital -> needle.isEmpty()
                        || hospital.name().toLowerCase(Locale.ROOT).contains(needle)
                        || hospital.hospitalId().toLowerCase(Locale.ROOT).contains(needle)
                        || hospital.area().displayName().toLowerCase(Locale.ROOT).contains(needle))
                .toList();
    }

    public List<Hospital> findAcceptingPatients() {
        return repository.findAcceptingPatients();
    }
}
