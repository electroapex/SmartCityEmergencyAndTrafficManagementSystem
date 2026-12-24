package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.formatters.Output;
import com.smartcity.config.ApplicationConfig;
import com.smartcity.config.ColorMode;
import com.smartcity.config.LogLevel;
import com.smartcity.persistence.backup.BackupService;
import com.smartcity.persistence.backup.RestoreService;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.JsonMapperFactory;
import com.smartcity.persistence.json.StorageInitializer;
import com.smartcity.persistence.json.StorageLayout;
import com.smartcity.persistence.repositories.AmbulanceJourneyRepository;
import com.smartcity.persistence.repositories.AreaRepository;
import com.smartcity.persistence.repositories.EmergencyRepository;
import com.smartcity.persistence.repositories.HospitalRepository;
import com.smartcity.persistence.repositories.HuffmanMessageRepository;
import com.smartcity.persistence.repositories.JsonAmbulanceJourneyRepository;
import com.smartcity.persistence.repositories.JsonAreaRepository;
import com.smartcity.persistence.repositories.JsonEmergencyRepository;
import com.smartcity.persistence.repositories.JsonHospitalRepository;
import com.smartcity.persistence.repositories.JsonHuffmanMessageRepository;
import com.smartcity.persistence.repositories.JsonPatientRepository;
import com.smartcity.persistence.repositories.JsonReroutingHistoryRepository;
import com.smartcity.persistence.repositories.JsonRoadHistoryRepository;
import com.smartcity.persistence.repositories.JsonRoadRepository;
import com.smartcity.persistence.repositories.JsonTrafficSignalRepository;
import com.smartcity.persistence.repositories.PatientRepository;
import com.smartcity.persistence.repositories.ReroutingHistoryRepository;
import com.smartcity.persistence.repositories.RoadHistoryRepository;
import com.smartcity.persistence.repositories.RoadRepository;
import com.smartcity.persistence.repositories.TrafficSignalRepository;
import com.smartcity.services.AmbulanceJourneyService;
import com.smartcity.services.DashboardService;
import com.smartcity.services.DataExportService;
import com.smartcity.services.EmergencyDispatchService;
import com.smartcity.services.EmergencyService;
import com.smartcity.services.HealthCheckService;
import com.smartcity.services.HuffmanService;
import com.smartcity.services.HospitalAdmissionService;
import com.smartcity.services.HospitalService;
import com.smartcity.services.PatientService;
import com.smartcity.services.RoadService;
import com.smartcity.services.RouteService;
import com.smartcity.services.SystemInfoService;
import com.smartcity.services.TrafficSignalService;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Path;

/** Builds an isolated, repository-backed {@link TuiContext} for screen tests. */
final class TuiTestContext {

    private TuiTestContext() {
    }

    record Harness(
            TuiContext context,
            RoadService roads,
            RouteService routing,
            AmbulanceJourneyService journeys) {
    }

    static Harness create(Path tempDirectory) {
        Path root = tempDirectory.resolve("data");
        ApplicationConfig config = new ApplicationConfig(
                "SmartCity Command Center", "test",
                tempDirectory.resolve("config.json"), false,
                root, tempDirectory.resolve("backups"), tempDirectory.resolve("logs"),
                ColorMode.NEVER, LogLevel.WARN);
        Output output = new Output(
                new PrintWriter(new StringWriter()), new PrintWriter(new StringWriter()), false);
        StorageLayout layout = new StorageLayout(root);
        JsonFileStore store = new JsonFileStore(JsonMapperFactory.create());
        new StorageInitializer(layout, store).initialize();

        EmergencyRepository emergenciesRepo = new JsonEmergencyRepository(store, layout);
        HospitalRepository hospitalsRepo = new JsonHospitalRepository(store, layout);
        PatientRepository patientsRepo = new JsonPatientRepository(store, layout);
        AreaRepository areasRepo = new JsonAreaRepository(store, layout);
        RoadRepository roadsRepo = new JsonRoadRepository(store, layout);
        RoadHistoryRepository historyRepo = new JsonRoadHistoryRepository(store, layout);
        AmbulanceJourneyRepository journeyRepo = new JsonAmbulanceJourneyRepository(store, layout);
        ReroutingHistoryRepository reroutingRepo = new JsonReroutingHistoryRepository(store, layout);
        HuffmanMessageRepository huffmanRepo = new JsonHuffmanMessageRepository(store, layout);
        TrafficSignalRepository signalsRepo = new JsonTrafficSignalRepository(store, layout);

        EmergencyService emergencies = new EmergencyService(emergenciesRepo);
        EmergencyDispatchService dispatches = new EmergencyDispatchService(emergencies);
        HospitalService hospitals = new HospitalService(hospitalsRepo, patientsRepo);
        PatientService patients = new PatientService(patientsRepo);
        RoadService roads = new RoadService(roadsRepo, areasRepo, historyRepo);
        RouteService routing = new RouteService(roads);
        AmbulanceJourneyService journeys = new AmbulanceJourneyService(
                roads, routing, dispatches, hospitals, journeyRepo, reroutingRepo);
        HuffmanService compression = new HuffmanService(huffmanRepo);
        TrafficSignalService signals = new TrafficSignalService(signalsRepo);
        StorageInitializer initializer = new StorageInitializer(layout, store);
        BackupService backupService = new BackupService(layout, store, initializer);

        TuiContext context = new TuiContext(
                config,
                output,
                new SystemInfoService(config),
                new HealthCheckService(config),
                emergencies,
                dispatches,
                hospitals,
                new HospitalAdmissionService(hospitalsRepo, patientsRepo),
                roads,
                routing,
                journeys,
                compression,
                signals,
                backupService,
                new RestoreService(layout, backupService, initializer),
                new DataExportService(store, emergenciesRepo, hospitalsRepo, patientsRepo,
                        roadsRepo, signalsRepo, journeyRepo, reroutingRepo, huffmanRepo),
                new DashboardService(emergencies, hospitals, patients, roads, signals));
        return new Harness(context, roads, routing, journeys);
    }
}
