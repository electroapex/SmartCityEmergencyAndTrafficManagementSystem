package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.formatters.Output;
import com.smartcity.config.ApplicationConfig;
import com.smartcity.persistence.backup.BackupService;
import com.smartcity.persistence.backup.RestoreService;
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

import java.util.Objects;

/**
 * Everything the interactive screens may call. Screens never touch
 * repositories or JSON files directly.
 */
public record TuiContext(
        ApplicationConfig config,
        Output output,
        SystemInfoService systemInfo,
        HealthCheckService health,
        EmergencyService emergencies,
        EmergencyDispatchService dispatches,
        HospitalService hospitals,
        HospitalAdmissionService admissions,
        RoadService roads,
        RouteService routing,
        AmbulanceJourneyService journeys,
        HuffmanService compression,
        TrafficSignalService signals,
        BackupService backups,
        RestoreService restores,
        DataExportService exports,
        DashboardService dashboard) {

    public TuiContext {
        Objects.requireNonNull(config, "config");
        Objects.requireNonNull(output, "output");
        Objects.requireNonNull(systemInfo, "systemInfo");
        Objects.requireNonNull(health, "health");
        Objects.requireNonNull(emergencies, "emergencies");
        Objects.requireNonNull(dispatches, "dispatches");
        Objects.requireNonNull(hospitals, "hospitals");
        Objects.requireNonNull(admissions, "admissions");
        Objects.requireNonNull(roads, "roads");
        Objects.requireNonNull(routing, "routing");
        Objects.requireNonNull(journeys, "journeys");
        Objects.requireNonNull(compression, "compression");
        Objects.requireNonNull(signals, "signals");
        Objects.requireNonNull(backups, "backups");
        Objects.requireNonNull(restores, "restores");
        Objects.requireNonNull(exports, "exports");
        Objects.requireNonNull(dashboard, "dashboard");
    }
}
