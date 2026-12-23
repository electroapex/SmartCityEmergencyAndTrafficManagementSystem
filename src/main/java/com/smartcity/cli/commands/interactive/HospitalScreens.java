package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.models.Hospital;
import com.smartcity.domain.models.Patient;

import java.util.List;

/**
 * Hospital Management screens.
 */
public final class HospitalScreens {

    private HospitalScreens() {
    }

    public static TuiScreen menu(TuiContext context) {
        TuiTheme style = ScreenSupport.style(context);
        return new MenuScreen("Hospital Management", List.of(
                MenuItem.of("Register Hospital", "Add a hospital and its capacity",
                        () -> ScreenResult.push(registerHospitalForm(context, style))),
                MenuItem.of("View Hospitals", "Browse hospitals with pagination",
                        () -> ScreenResult.push(hospitalsTable(context, style))),
                MenuItem.of("Search Hospital", "Filter hospitals by name or area",
                        () -> ScreenResult.push(searchForm(context, style))),
                MenuItem.of("Patient Management", "Register, admit and discharge patients",
                        () -> ScreenResult.push(patientMenu(context, style))),
                MenuItem.of("Hospital Bed Availability", "Compare available and total beds",
                        () -> ScreenResult.push(bedAvailabilityTable(context, style))),
                MenuItem.of("Back to Dashboard", "Return to the dashboard", ScreenResult::pop)
        ), ScreenResult::pop, style);
    }

    private static TuiScreen patientMenu(TuiContext context, TuiTheme style) {
        return new MenuScreen("Patient Management", List.of(
                MenuItem.of("Register Patient", "Create a patient record",
                        () -> ScreenResult.push(registerPatientForm(context, style))),
                MenuItem.of("View Patients", "Browse all patient records",
                        () -> ScreenResult.push(patientsTable(context, style))),
                MenuItem.of("Admit Patient", "Assign a patient to a hospital bed",
                        () -> ScreenResult.push(admitPatientForm(context, style))),
                MenuItem.of("Discharge Patient", "Free the patient's hospital bed",
                        () -> ScreenResult.push(dischargePatientForm(context, style))),
                MenuItem.of("Back to Hospital Management", "Return to the hospital menu",
                        ScreenResult::pop)
        ), ScreenResult::pop, style);
    }

    private static TuiScreen registerHospitalForm(TuiContext context, TuiTheme style) {
        List<FormField> fields = List.of(
                TextField.required("name", "Hospital Name"),
                new ChoiceField<>("area", "City Area", true,
                        List.of(CityArea.values()), CityArea::displayName),
                TextField.required("beds", "Total Beds", FormValidators.positiveInteger()),
                TextField.required("emergency", "Emergency Capacity",
                        FormValidators.nonNegativeInteger()),
                TextField.required("contact", "Contact Number", FormValidators.contactNumber()));

        return new FormScreen("Register Hospital", fields, form -> {
            Hospital hospital = context.hospitals().register(
                    form.text("name"),
                    form.choice("area"),
                    form.integer("beds"),
                    form.integer("emergency"),
                    form.text("contact"));
            return ScreenResult.replace(ScreenSupport.success(
                    style,
                    "Hospital Registered",
                    "Hospital " + hospital.hospitalId() + " was registered successfully.",
                    List.of(
                            "Name: " + hospital.name(),
                            "Area: " + hospital.area().displayName(),
                            "Beds: " + hospital.availableBeds() + "/" + hospital.totalBeds())));
        }, ScreenResult::pop, style);
    }

    private static TuiScreen hospitalsTable(TuiContext context, TuiTheme style) {
        return new TableScreen<>(
                "Hospitals",
                context.hospitals()::findAll,
                hospitalColumns(),
                hospital -> ScreenResult.push(hospitalDetail(hospital, style)),
                ScreenResult::pop,
                style);
    }

    private static TuiScreen searchForm(TuiContext context, TuiTheme style) {
        return new FormScreen(
                "Search Hospital",
                List.of(TextField.optional("query", "Search Text")),
                form -> {
                    String query = form.text("query");
                    return ScreenResult.push(new TableScreen<>(
                            "Hospital Search Results",
                            () -> context.hospitals().search(query, null),
                            hospitalColumns(),
                            hospital -> ScreenResult.push(hospitalDetail(hospital, style)),
                            ScreenResult::pop,
                            style));
                },
                ScreenResult::pop,
                style);
    }

    private static TuiScreen registerPatientForm(TuiContext context, TuiTheme style) {
        List<FormField> fields = List.of(
                TextField.required("name", "Patient Name"),
                TextField.required("severity", "Severity (1-10)",
                        FormValidators.integerRange(1, 10)),
                new ChoiceField<>("hospital", "Assigned Hospital", true,
                        context.hospitals().findAll(), HospitalScreens::hospitalLabel));

        return new FormScreen("Register Patient", fields, form -> {
            Hospital hospital = form.choice("hospital");
            Patient patient = context.patients().register(
                    form.text("name"), form.integer("severity"), hospital.hospitalId());
            return ScreenResult.replace(ScreenSupport.success(
                    style,
                    "Patient Registered",
                    "Patient " + patient.patientId() + " was registered.",
                    List.of(
                            "Name: " + patient.name(),
                            "Severity: " + patient.severityScore(),
                            "Status: " + patient.status())));
        }, ScreenResult::pop, style);
    }

    private static TuiScreen patientsTable(TuiContext context, TuiTheme style) {
        return new TableScreen<>(
                "Patients",
                context.patients()::findAll,
                List.of(
                        TableColumn.of("ID", Patient::patientId),
                        TableColumn.of("Name", Patient::name),
                        TableColumn.of("Severity", patient -> Integer.toString(patient.severityScore())),
                        TableColumn.of("Hospital", Patient::assignedHospitalId),
                        TableColumn.of("Status", patient -> patient.status().name()),
                        TableColumn.of("Admitted", patient -> TuiFormats.timestamp(patient.admittedAt()))),
                patient -> ScreenResult.push(patientDetail(patient, style)),
                ScreenResult::pop,
                style);
    }

    private static TuiScreen admitPatientForm(TuiContext context, TuiTheme style) {
        List<Patient> candidates = context.patients().findAll().stream()
                .filter(patient -> !patient.status().isActive())
                .toList();
        List<FormField> fields = List.of(
                new ChoiceField<>("patient", "Patient", true, candidates,
                        patient -> patient.patientId() + "  " + patient.name()
                                + "  severity " + patient.severityScore()),
                new ChoiceField<>("hospital", "Hospital", true,
                        context.hospitals().findAcceptingPatients(), HospitalScreens::hospitalLabel));

        return new FormScreen("Admit Patient", fields, form -> {
            Patient patient = form.choice("patient");
            Hospital hospital = form.choice("hospital");
            Patient admitted = context.admissions().admit(
                    hospital.hospitalId(), patient.patientId());
            return ScreenResult.replace(ScreenSupport.success(
                    style,
                    "Patient Admitted",
                    "Patient " + admitted.patientId() + " was admitted to "
                            + admitted.assignedHospitalId() + ".",
                    List.of(
                            "Status: " + admitted.status(),
                            "Severity: " + admitted.severityScore())));
        }, ScreenResult::pop, style);
    }

    private static TuiScreen dischargePatientForm(TuiContext context, TuiTheme style) {
        List<FormField> fields = List.of(
                new ChoiceField<>("patient", "Admitted Patient", true,
                        context.patients().findActive(),
                        patient -> patient.patientId() + "  " + patient.name()
                                + "  at " + patient.assignedHospitalId()));

        return new FormScreen("Discharge Patient", fields, form -> {
            Patient patient = form.choice("patient");
            Patient discharged = context.admissions().discharge(
                    patient.assignedHospitalId(), patient.patientId());
            return ScreenResult.replace(ScreenSupport.success(
                    style,
                    "Patient Discharged",
                    "Patient " + discharged.patientId() + " was discharged.",
                    List.of("Status: " + discharged.status())));
        }, ScreenResult::pop, style);
    }

    private static TuiScreen bedAvailabilityTable(TuiContext context, TuiTheme style) {
        return new TableScreen<>(
                "Hospital Bed Availability",
                context.hospitals()::findAll,
                List.of(
                        TableColumn.of("ID", Hospital::hospitalId),
                        TableColumn.of("Hospital", Hospital::name),
                        TableColumn.of("Area", hospital -> hospital.area().displayName()),
                        TableColumn.of("Available", hospital -> Integer.toString(hospital.availableBeds())),
                        TableColumn.of("Total", hospital -> Integer.toString(hospital.totalBeds())),
                        TableColumn.of("Occupancy", hospital -> TuiFormats.percent(hospital.occupancyRate())),
                        TableColumn.of("Status", hospital -> hospital.status().name())),
                hospital -> ScreenResult.push(hospitalDetail(hospital, style)),
                ScreenResult::pop,
                style);
    }

    private static List<TableColumn<Hospital>> hospitalColumns() {
        return List.of(
                TableColumn.of("ID", Hospital::hospitalId),
                TableColumn.of("Name", Hospital::name),
                TableColumn.of("Area", hospital -> hospital.area().displayName()),
                TableColumn.of("Beds", hospital -> hospital.availableBeds() + "/" + hospital.totalBeds()),
                TableColumn.of("Emergency", hospital -> Integer.toString(hospital.emergencyCapacity())),
                TableColumn.of("Status", hospital -> hospital.status().name()));
    }

    private static TuiScreen hospitalDetail(Hospital hospital, TuiTheme style) {
        return new InfoScreen(
                "Hospital " + hospital.hospitalId(),
                () -> List.of(
                        "Hospital ID:        " + hospital.hospitalId(),
                        "Name:               " + hospital.name(),
                        "City area:          " + hospital.area().displayName(),
                        "Total beds:         " + hospital.totalBeds(),
                        "Available beds:     " + hospital.availableBeds(),
                        "Occupied beds:      " + hospital.occupiedBeds(),
                        "Occupancy:          " + TuiFormats.percent(hospital.occupancyRate()),
                        "Emergency capacity: " + hospital.emergencyCapacity(),
                        "Contact:            " + hospital.contactNumber(),
                        "Status:             " + hospital.status()),
                ScreenResult::pop,
                style);
    }

    private static TuiScreen patientDetail(Patient patient, TuiTheme style) {
        return new InfoScreen(
                "Patient " + patient.patientId(),
                () -> List.of(
                        "Patient ID:  " + patient.patientId(),
                        "Name:        " + patient.name(),
                        "Severity:    " + patient.severityScore() + " (1-10)",
                        "Critical:    " + TuiFormats.yesNo(patient.isCritical()),
                        "Hospital:    " + patient.assignedHospitalId(),
                        "Admitted at: " + TuiFormats.timestamp(patient.admittedAt()),
                        "Status:      " + patient.status()),
                ScreenResult::pop,
                style);
    }

    private static String hospitalLabel(Hospital hospital) {
        return hospital.hospitalId() + "  " + hospital.name()
                + "  (" + hospital.availableBeds() + "/" + hospital.totalBeds() + " beds)";
    }
}
