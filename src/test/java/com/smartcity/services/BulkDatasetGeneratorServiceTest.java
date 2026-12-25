package com.smartcity.services;

import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.JsonMapperFactory;
import com.smartcity.persistence.json.StorageInitializer;
import com.smartcity.persistence.json.StorageLayout;
import com.smartcity.persistence.repositories.JsonEmergencyRepository;
import com.smartcity.persistence.repositories.JsonHospitalRepository;
import com.smartcity.persistence.repositories.JsonHuffmanMessageRepository;
import com.smartcity.persistence.repositories.JsonPatientRepository;
import com.smartcity.persistence.repositories.JsonTrafficSignalRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BulkDatasetGeneratorServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void generatesAndPersistsBulkRecordsAcrossAllSections() {
        StorageLayout layout = new StorageLayout(tempDir);
        JsonFileStore store = new JsonFileStore(JsonMapperFactory.create());
        new StorageInitializer(layout, store).initialize();

        JsonEmergencyRepository emergencies = new JsonEmergencyRepository(store, layout);
        JsonHospitalRepository hospitals = new JsonHospitalRepository(store, layout);
        JsonPatientRepository patients = new JsonPatientRepository(store, layout);
        JsonTrafficSignalRepository signals = new JsonTrafficSignalRepository(store, layout);
        JsonHuffmanMessageRepository messages = new JsonHuffmanMessageRepository(store, layout);

        BulkDatasetGeneratorService generator = new BulkDatasetGeneratorService(
                emergencies, hospitals, patients, signals, new HuffmanService(messages));

        BulkDatasetGeneratorService.BulkGenerationSummary summary = generator.generateAll(10, 42L);
        assertEquals(10, summary.emergenciesCreated());
        assertEquals(10, summary.hospitalsCreated());
        assertEquals(10, summary.patientsCreated());
        assertEquals(10, summary.trafficSignalsCreated());
        assertEquals(10, summary.huffmanMessagesCreated());

        assertEquals(10, emergencies.findAll().size());
        assertEquals(10, hospitals.findAll().size());
        assertEquals(10, patients.findAll().size());
        assertEquals(10, signals.findAll().size());
        assertEquals(10, messages.findAll().size());
    }
}
