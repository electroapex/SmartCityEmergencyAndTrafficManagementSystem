package com.smartcity.services;

import com.smartcity.algorithms.HospitalAVLTree;
import com.smartcity.algorithms.HospitalLRUCache;
import com.smartcity.common.exceptions.DomainRuleException;
import com.smartcity.common.exceptions.EntityNotFoundException;
import com.smartcity.common.exceptions.SmartCityException;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.PatientStatus;
import com.smartcity.domain.models.CacheStatistics;
import com.smartcity.domain.models.Hospital;
import com.smartcity.domain.models.Patient;
import com.smartcity.persistence.RepositoryTransaction;
import com.smartcity.persistence.repositories.HospitalRepository;
import com.smartcity.persistence.repositories.PatientRepository;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Hospital and patient workflows on top of the JSON repositories.
 *
 * <p>The AVL tree indexes active (admitted / under-treatment) patients by ID.
 * It is rebuilt from persisted records on startup; the JSON repository remains
 * the source of truth. Related hospital and patient updates are applied in a
 * {@link RepositoryTransaction} so a failed write rolls back both files.</p>
 */
public final class HospitalService {

    private static final int DEFAULT_CACHE_CAPACITY = 32;

    private final HospitalRepository hospitalRepository;
    private final PatientRepository patientRepository;
    private final HospitalAVLTree<Patient> activePatients = new HospitalAVLTree<>();
    private final HospitalLRUCache<String, Object> cache = new HospitalLRUCache<>(DEFAULT_CACHE_CAPACITY);

    public HospitalService(HospitalRepository hospitalRepository, PatientRepository patientRepository) {
        this.hospitalRepository = Objects.requireNonNull(hospitalRepository, "hospitalRepository");
        this.patientRepository = Objects.requireNonNull(patientRepository, "patientRepository");
        rebuildTree();
    }

    public Hospital registerHospital(
            String name, CityArea area, int totalBeds, int emergencyCapacity, String contactNumber) {
        String id = com.smartcity.common.utilities.SequentialIds.next(
                "H", hospitalRepository.findAll().stream().map(Hospital::hospitalId).toList(), 3);
        Hospital hospital = new Hospital(
                id, name, area, totalBeds, totalBeds, emergencyCapacity,
                contactNumber, com.smartcity.domain.enums.HospitalStatus.OPERATIONAL);
        return hospitalRepository.save(hospital);
    }

    public Hospital updateHospital(
            String hospitalId,
            String name,
            CityArea area,
            int emergencyCapacity,
            String contactNumber,
            com.smartcity.domain.enums.HospitalStatus status) {
        Hospital existing = requireHospital(hospitalId);
        if (contactNumber != null) {
            com.smartcity.common.utilities.DomainValidation.requireContactNumber(
                    contactNumber, "contactNumber");
        }
        if (emergencyCapacity > existing.totalBeds()) {
            throw new IllegalArgumentException(
                    "Emergency capacity must not exceed total beds (" + existing.totalBeds() + ")");
        }
        Hospital updated = new Hospital(
                existing.hospitalId(),
                name == null ? existing.name() : name,
                area == null ? existing.area() : area,
                existing.totalBeds(),
                existing.availableBeds(),
                emergencyCapacity,
                contactNumber == null ? existing.contactNumber() : contactNumber,
                status);
        Hospital saved = hospitalRepository.update(updated);
        cache.put(hospitalCacheKey(saved.hospitalId()), saved);
        return saved;
    }

    public boolean deleteHospital(String hospitalId) {
        requireHospital(hospitalId);
        long occupied = patientRepository.findAll().stream()
                .filter(patient -> patient.status().isActive()
                        && hospitalId.equals(patient.assignedHospitalId()))
                .count();
        if (occupied > 0) {
            throw new DomainRuleException(
                    "Cannot delete hospital '" + hospitalId + "' while " + occupied
                            + " patient(s) are admitted.");
        }
        boolean deleted = hospitalRepository.deleteById(hospitalId);
        if (deleted) {
            cache.remove(hospitalCacheKey(hospitalId));
        }
        return deleted;
    }

    public List<Hospital> findAllHospitals() {
        return hospitalRepository.findAll().stream()
                .sorted(Comparator.comparing(Hospital::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public Optional<Hospital> findHospital(String hospitalId) {
        String key = hospitalCacheKey(hospitalId);
        Optional<Object> cached = cache.get(key);
        if (cached.isPresent() && cached.get() instanceof Hospital hospital) {
            return Optional.of(hospital);
        }
        Optional<Hospital> found = hospitalRepository.findById(hospitalId);
        found.ifPresent(hospital -> cache.put(key, hospital));
        return found;
    }

    public CacheStatistics cacheStatistics() {
        return cache.statistics();
    }

    public List<HospitalLRUCache.CacheEntry<String, Object>> cacheEntriesMostRecentFirst() {
        return cache.entriesMostRecentFirst();
    }

    public void setCacheCapacity(int newCapacity) {
        cache.setCapacity(newCapacity);
    }

    public void clearCache() {
        cache.clear();
    }

    public void invalidateHospitalCache(String hospitalId) {
        cache.remove(hospitalCacheKey(hospitalId));
    }

    public void invalidatePatientCache(String patientId) {
        cache.remove(patientCacheKey(patientId));
    }

    private static String hospitalCacheKey(String hospitalId) {
        return "H:" + hospitalId;
    }

    private static String patientCacheKey(String patientId) {
        return "P:" + patientId;
    }

    public List<Hospital> searchHospitals(String query) {
        String needle = query == null ? "" : query.trim().toLowerCase(java.util.Locale.ROOT);
        return findAllHospitals().stream()
                .filter(hospital -> needle.isEmpty()
                        || hospital.hospitalId().toLowerCase(java.util.Locale.ROOT).contains(needle)
                        || hospital.name().toLowerCase(java.util.Locale.ROOT).contains(needle)
                        || hospital.area().displayName().toLowerCase(java.util.Locale.ROOT).contains(needle))
                .toList();
    }

    public Patient registerPatient(String name, int severityScore, String hospitalId) {
        requireHospital(hospitalId);
        String id = com.smartcity.common.utilities.SequentialIds.next(
                "P", patientRepository.findAll().stream().map(Patient::patientId).toList(), 4);
        Patient patient = new Patient(
                id, name, severityScore, hospitalId, Instant.now(), PatientStatus.REGISTERED);
        return patientRepository.save(patient);
    }

    public Patient admit(String hospitalId, String patientId) {
        Hospital hospital = requireHospital(hospitalId);
        Patient patient = requirePatient(patientId);
        if (!hospital.status().acceptsPatients()) {
            throw new DomainRuleException("Hospital '" + hospitalId + "' is not accepting patients.");
        }
        if (hospital.availableBeds() <= 0) {
            throw new DomainRuleException("Hospital '" + hospitalId + "' has no available beds.");
        }
        if (patient.status().isActive()) {
            throw new DomainRuleException("Patient '" + patientId + "' is already active.");
        }
        Patient admitted = new Patient(
                patient.patientId(),
                patient.name(),
                patient.severityScore(),
                hospitalId,
                Instant.now(),
                PatientStatus.ADMITTED);
        Hospital withBedUsed = hospital.withAvailableBeds(hospital.availableBeds() - 1);

        applyTransaction(
                () -> patientRepository.update(admitted),
                () -> patientRepository.update(patient),
                () -> hospitalRepository.update(withBedUsed),
                () -> hospitalRepository.update(hospital));
        activePatients.insert(admitted.patientId(), admitted);
        cache.put(hospitalCacheKey(withBedUsed.hospitalId()), withBedUsed);
        return admitted;
    }

    public Patient discharge(String patientId) {
        Patient patient = requirePatient(patientId);
        if (!patient.status().isActive()) {
            throw new DomainRuleException("Patient '" + patientId + "' is not currently admitted.");
        }
        Hospital hospital = requireHospital(patient.assignedHospitalId());
        Patient discharged = new Patient(
                patient.patientId(),
                patient.name(),
                patient.severityScore(),
                patient.assignedHospitalId(),
                patient.admittedAt(),
                PatientStatus.DISCHARGED);
        Hospital withBedFreed = hospital.withAvailableBeds(hospital.availableBeds() + 1);

        applyTransaction(
                () -> patientRepository.update(discharged),
                () -> patientRepository.update(patient),
                () -> hospitalRepository.update(withBedFreed),
                () -> hospitalRepository.update(hospital));
        activePatients.remove(patientId);
        cache.put(hospitalCacheKey(withBedFreed.hospitalId()), withBedFreed);
        return discharged;
    }

    public Patient updatePatient(String patientId, String name, int severityScore) {
        Patient existing = requirePatient(patientId);
        Patient updated = new Patient(
                existing.patientId(),
                name == null ? existing.name() : name,
                severityScore,
                existing.assignedHospitalId(),
                existing.admittedAt(),
                existing.status());
        Patient saved = patientRepository.update(updated);
        if (saved.status().isActive()) {
            activePatients.remove(patientId);
            activePatients.insert(saved.patientId(), saved);
        }
        return saved;
    }

    public List<Patient> findAllPatients() {
        return patientRepository.findAll().stream()
                .sorted(Comparator.comparing(Patient::patientId))
                .toList();
    }

    public List<Patient> searchPatients(String query) {
        String needle = query == null ? "" : query.trim().toLowerCase(java.util.Locale.ROOT);
        return findAllPatients().stream()
                .filter(patient -> needle.isEmpty()
                        || patient.patientId().toLowerCase(java.util.Locale.ROOT).contains(needle)
                        || patient.name().toLowerCase(java.util.Locale.ROOT).contains(needle))
                .toList();
    }

    public Optional<Patient> findPatient(String patientId) {
        return patientRepository.findById(patientId);
    }

    public HospitalAVLTree<Patient> activePatientTree() {
        return activePatients;
    }

    public List<Hospital> findAll() {
        return findAllHospitals();
    }

    public Hospital register(
            String name, CityArea area, int totalBeds, int emergencyCapacity, String contactNumber) {
        return registerHospital(name, area, totalBeds, emergencyCapacity, contactNumber);
    }

    public List<Hospital> search(String query, CityArea area) {
        return searchHospitals(query == null ? "" : query).stream()
                .filter(hospital -> area == null || hospital.area() == area)
                .toList();
    }

    public List<Hospital> findAcceptingPatients() {
        return findAllHospitals().stream()
                .filter(hospital -> hospital.status().acceptsPatients()
                        && hospital.availableBeds() > 0)
                .toList();
    }

    public Patient registerNewPatient(String name, int severityScore, String assignedHospitalId) {
        return registerPatient(name, severityScore, assignedHospitalId);
    }

    public List<Patient> findActive() {
        return findAllPatients().stream().filter(patient -> patient.status().isActive()).toList();
    }

    public HospitalOverview overview() {
        List<Hospital> hospitals = findAllHospitals();
        List<Patient> patients = findAllPatients();
        int totalAvailable = hospitals.stream().mapToInt(Hospital::availableBeds).sum();
        int totalBeds = hospitals.stream().mapToInt(Hospital::totalBeds).sum();
        long fullHospitals = hospitals.stream()
                .filter(hospital -> hospital.availableBeds() == 0)
                .count();
        List<Patient> recentAdmissions = patients.stream()
                .filter(patient -> patient.status().isActive())
                .sorted(Comparator.comparing(Patient::admittedAt).reversed())
                .limit(3)
                .toList();
        return new HospitalOverview(
                hospitals.size(),
                patients.size(),
                totalAvailable,
                totalBeds - totalAvailable,
                fullHospitals,
                recentAdmissions);
    }

    /**
     * Rebuilds the AVL tree from persisted active patient records. The JSON
     * repository is the source of truth; the tree never persists its nodes.
     */
    public void rebuildTree() {
        activePatients.clear();
        for (Patient patient : patientRepository.findAll()) {
            if (patient.status().isActive()) {
                activePatients.insert(patient.patientId(), patient);
            }
        }
    }

    private void applyTransaction(
            Runnable applyPatient, Runnable rollbackPatient,
            Runnable applyHospital, Runnable rollbackHospital) {
        RepositoryTransaction transaction = new RepositoryTransaction();
        transaction.add(applyPatient, rollbackPatient);
        transaction.add(applyHospital, rollbackHospital);
        transaction.commit();
    }

    private Hospital requireHospital(String hospitalId) {
        return hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Hospital '" + hospitalId + "' was not found."));
    }

    private Patient requirePatient(String patientId) {
        return patientRepository.findById(patientId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Patient '" + patientId + "' was not found."));
    }

    public record HospitalOverview(
            int totalHospitals,
            int totalPatients,
            int availableBeds,
            int occupiedBeds,
            long fullHospitals,
            List<Patient> recentlyAdmitted) {

        public HospitalOverview {
            recentlyAdmitted = List.copyOf(recentlyAdmitted);
        }
    }
}
