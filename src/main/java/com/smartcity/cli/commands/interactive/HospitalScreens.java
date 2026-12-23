package com.smartcity.cli.commands.interactive;

import com.smartcity.algorithms.HospitalAVLTree;
import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.common.exceptions.DomainRuleException;
import com.smartcity.common.exceptions.SmartCityException;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.HospitalStatus;
import com.smartcity.domain.enums.PatientStatus;
import com.smartcity.domain.models.Hospital;
import com.smartcity.domain.models.Patient;
import com.smartcity.services.HospitalService;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Hospital Management dashboard and all hospital/patient screens, backed by the
 * custom AVL tree and the existing JSON repositories.
 */
public final class HospitalScreens {

    private HospitalScreens() {
    }

    public static TuiScreen menu(TuiContext context) {
        TuiTheme theme = ScreenSupport.style(context);
        return new MenuScreen(
                "Hospital Management",
                () -> overviewLines(context, theme),
                List.of(
                        MenuItem.of("Register Hospital", "Register a hospital with its area, beds and emergency capacity",
                                () -> ScreenResult.push(registerHospitalForm(context, theme))),
                        MenuItem.of("View Hospitals", "View all hospitals in pages sorted by ID or name",
                                () -> ScreenResult.push(sortForm(context, theme, false))),
                        MenuItem.of("Search Hospital", "Search registered hospitals by ID, name or city area",
                                () -> ScreenResult.push(searchHospitalForm(context, theme))),
                        MenuItem.of("Update Hospital", "Update hospital name, location, emergency capacity or status",
                                () -> ScreenResult.push(updateHospitalForm(context, theme))),
                        MenuItem.of("Delete Hospital", "Delete a hospital only when no patients are admitted",
                                () -> ScreenResult.push(deleteHospitalForm(context, theme))),
                        MenuItem.of("Patient Management", "Register, admit, update, search and discharge patients via the AVL tree",
                                () -> ScreenResult.push(patientMenu(context, theme))),
                        MenuItem.of("Hospital Bed Availability", "Check free beds, total capacity and occupancy per hospital",
                                () -> ScreenResult.push(bedAvailabilityTable(context, theme))),
                        MenuItem.of("AVL Tree Inspection", "Inspect AVL heights, balance factors and node relationships",
                                () -> ScreenResult.push(avlInspection(context, theme))),
                        MenuItem.of("Return to Main Dashboard", "Back to the dashboard", ScreenResult::pop)),
                (item, index) -> switch (index) {
                    case 0 -> theme.successBadge("ADD ");
                    case 1 -> theme.infoBadge("LIST");
                    case 2 -> theme.accent("SRCH");
                    case 3 -> theme.warningBadge("EDIT");
                    case 4 -> theme.errorBadge("DEL ");
                    case 5 -> theme.violet("PTNT");
                    case 6 -> theme.teal("BEDS");
                    case 7 -> theme.amber("AVL ");
                    default -> theme.dim("BACK");
                },
                ScreenResult::pop,
                theme);
    }

    private static List<String> overviewLines(TuiContext context, TuiTheme theme) {
        HospitalService.HospitalOverview overview = context.hospitals().overview();
        List<String> lines = new ArrayList<>();
        lines.add(theme.accent("◆  HOSPITAL OVERVIEW"));
        lines.add("  Total hospitals: " + theme.bold(Integer.toString(overview.totalHospitals()))
                + "   Patients: " + theme.violet(Integer.toString(overview.totalPatients())));
        lines.add("  Available beds: " + theme.green(Integer.toString(overview.availableBeds()))
                + "   Occupied: " + theme.amber(Integer.toString(overview.occupiedBeds()))
                + "   Full: " + theme.red(Long.toString(overview.fullHospitals())));
        lines.add(theme.violet("◆  RECENTLY ADMITTED"));
        if (overview.recentlyAdmitted().isEmpty()) {
            lines.add("  No active admissions yet.");
        } else {
            for (Patient patient : overview.recentlyAdmitted()) {
                lines.add("  " + patient.patientId() + "  " + patient.name()
                        + "  → " + patient.assignedHospitalId()
                        + "  severity " + patient.severityScore());
            }
        }
        lines.add("");
        return lines;
    }

    private static TuiScreen patientMenu(TuiContext context, TuiTheme theme) {
        return new MenuScreen(
                "Patient Management",
                () -> List.of(
                        theme.accent("◆  ACTIVE PATIENTS IN AVL TREE: "
                                + context.hospitals().activePatientTree().size()),
                        ""),
                List.of(
                        MenuItem.of("Admit Patient", "Create or select a patient, check a bed and insert into the AVL tree",
                                () -> ScreenResult.push(admitPatientForm(context, theme))),
                        MenuItem.of("Search Patient", "Find any patient record by ID or name",
                                () -> ScreenResult.push(searchPatientForm(context, theme))),
                        MenuItem.of("View Patients", "Browse all patients in pages sorted by ID or name",
                                () -> ScreenResult.push(patientsTable(context, theme))),
                        MenuItem.of("Update Patient", "Update a patient name or severity score",
                                () -> ScreenResult.push(updatePatientForm(context, theme))),
                        MenuItem.of("Discharge Patient", "Discharge an admitted patient, free a bed and rebalance the AVL tree",
                                () -> ScreenResult.push(dischargePatientForm(context, theme))),
                        MenuItem.of("Back to Hospital Management", "Return to the hospital menu",
                                ScreenResult::pop)),
                ScreenResult::pop,
                theme);
    }

    private static TuiScreen registerHospitalForm(TuiContext context, TuiTheme theme) {
        List<FormField> fields = List.of(
                TextField.required("name", "Hospital Name"),
                new ChoiceField<>("area", "Location", true,
                        List.of(CityArea.values()), CityArea::displayName),
                TextField.required("beds", "Total Beds", FormValidators.positiveInteger()),
                TextField.required("contact", "Contact Number", FormValidators.contactNumber()),
                TextField.required("emergency", "Emergency Capacity",
                        FormValidators.nonNegativeInteger()));

        return new FormScreen("Register Hospital", fields, form -> {
            Hospital hospital = context.hospitals().registerHospital(
                    form.text("name"),
                    form.choice("area"),
                    form.integer("beds"),
                    form.integer("emergency"),
                    form.text("contact"));
            return ScreenResult.replace(ScreenSupport.success(
                    theme,
                    "Hospital Registered",
                    "Hospital " + hospital.hospitalId() + " was registered successfully.",
                    List.of(
                            "Name: " + hospital.name(),
                            "Location: " + hospital.area().displayName(),
                            "Beds: " + hospital.availableBeds() + "/" + hospital.totalBeds(),
                            "Emergency capacity: " + hospital.emergencyCapacity())));
        }, ScreenResult::pop, theme);
    }

    private static TuiScreen sortForm(TuiContext context, TuiTheme theme, boolean patients) {
        List<FormField> fields = List.of(
                new ChoiceField<>("sort", "Sort By", true,
                        List.of("ID", "NAME"), value -> value),
                new ChoiceField<>("order", "Order", true,
                        List.of("ASC", "DESC"), value -> value));
        return new FormScreen(
                patients ? "Sort Patients" : "Sort Hospitals",
                fields,
                form -> {
                    String sort = form.choice("sort");
                    boolean descending = "DESC".equals(form.choice("order"));
                    return ScreenResult.push(patients
                            ? patientsTable(context, theme, sort, descending)
                            : hospitalsTable(context, theme, sort, descending));
                },
                ScreenResult::pop,
                theme);
    }

    private static TuiScreen hospitalsTable(
            TuiContext context, TuiTheme theme, String sort, boolean descending) {
        return new TableScreen<>(
                "Hospitals (" + sort + " " + (descending ? "↓" : "↑") + ")",
                () -> {
                    Comparator<Hospital> comparator = "NAME".equals(sort)
                            ? Comparator.comparing(Hospital::name, String.CASE_INSENSITIVE_ORDER)
                            : Comparator.comparing(Hospital::hospitalId);
                    if (descending) {
                        comparator = comparator.reversed();
                    }
                    return context.hospitals().findAllHospitals().stream().sorted(comparator).toList();
                },
                hospitalColumns(),
                hospital -> ScreenResult.push(hospitalDetail(hospital, theme)),
                ScreenResult::pop,
                theme);
    }

    private static TuiScreen searchHospitalForm(TuiContext context, TuiTheme theme) {
        return new FormScreen(
                "Search Hospital",
                List.of(TextField.optional("query", "ID, Name or Area")),
                form -> {
                    String query = form.text("query");
                    return ScreenResult.push(new TableScreen<>(
                            "Hospital Search Results",
                            () -> context.hospitals().searchHospitals(query),
                            hospitalColumns(),
                            hospital -> ScreenResult.push(hospitalDetail(hospital, theme)),
                            ScreenResult::pop,
                            theme));
                },
                ScreenResult::pop,
                theme);
    }

    private static TuiScreen updateHospitalForm(TuiContext context, TuiTheme theme) {
        List<FormField> fields = List.of(
                new ChoiceField<>("hospital", "Hospital", true,
                        context.hospitals().findAllHospitals(), HospitalScreens::hospitalLabel),
                TextField.optional("name", "New Name"),
                new ChoiceField<>("area", "Location", true,
                        List.of(CityArea.values()), CityArea::displayName),
                TextField.optional("emergency", "Emergency Capacity",
                        FormValidators.optionalNonNegative()),
                TextField.optional("contact", "Contact Number", FormValidators.contactNumber()),
                new ChoiceField<>("status", "Status", true,
                        List.of(HospitalStatus.values()), HospitalStatus::name));

        return new FormScreen("Update Hospital", fields, form -> {
            Hospital selected = form.choice("hospital");
            int emergency = form.text("emergency").isBlank()
                    ? selected.emergencyCapacity()
                    : Integer.parseInt(form.text("emergency").trim());
            Hospital updated = context.hospitals().updateHospital(
                    selected.hospitalId(),
                    form.text("name").isBlank() ? null : form.text("name"),
                    form.choice("area"),
                    emergency,
                    form.text("contact").isBlank() ? null : form.text("contact"),
                    form.choice("status"));
            return ScreenResult.replace(ScreenSupport.success(
                    theme,
                    "Hospital Updated",
                    "Hospital " + updated.hospitalId() + " was updated.",
                    List.of(
                            "Name: " + updated.name(),
                            "Status: " + updated.status(),
                            "Beds: " + updated.availableBeds() + "/" + updated.totalBeds())));
        }, ScreenResult::pop, theme);
    }

    private static TuiScreen deleteHospitalForm(TuiContext context, TuiTheme theme) {
        ChoiceField<Hospital> choice = new ChoiceField<>(
                "hospital", "Hospital", true,
                context.hospitals().findAllHospitals(), HospitalScreens::hospitalLabel);
        return new FormScreen("Delete Hospital", List.of(choice), form -> {
            Hospital selected = form.choice("hospital");
            return ScreenResult.replace(new ConfirmationScreen(
                    "Confirm Hospital Deletion",
                    List.of(
                            "Delete " + selected.hospitalId() + " - " + selected.name() + "?",
                            "Hospitals with admitted patients cannot be deleted."),
                    "Delete",
                    "Cancel",
                    false,
                    () -> {
                        try {
                            context.hospitals().deleteHospital(selected.hospitalId());
                            return ScreenResult.replace(ScreenSupport.success(
                                    theme,
                                    "Hospital Deleted",
                                    "Hospital " + selected.hospitalId() + " was removed.",
                                    List.of()));
                        } catch (SmartCityException exception) {
                            return ScreenResult.replace(ScreenSupport.error(
                                    theme, "Deletion Failed", exception.getMessage(), List.of()));
                        }
                    },
                    ScreenResult::pop,
                    theme));
        }, ScreenResult::pop, theme);
    }

    private static TuiScreen admitPatientForm(TuiContext context, TuiTheme theme) {
        List<FormField> fields = List.of(
                TextField.optional("patientId", "Existing Patient ID (blank to create)",
                        FormValidators.identifier()),
                TextField.required("name", "Patient Name"),
                TextField.required("severity", "Severity (1-10)", FormValidators.integerRange(1, 10)),
                new ChoiceField<>("hospital", "Hospital", true,
                        context.hospitals().findAllHospitals(), HospitalScreens::hospitalLabel));

        return new FormScreen("Admit Patient", fields, form -> {
            Hospital hospital = form.choice("hospital");
            String existingId = form.text("patientId");
            Patient patient = existingId.isBlank()
                    ? context.hospitals().registerPatient(
                            form.text("name"), form.integer("severity"), hospital.hospitalId())
                    : context.hospitals().updatePatient(
                            existingId, form.text("name"), form.integer("severity"));
            Patient admitted = context.hospitals().admit(hospital.hospitalId(), patient.patientId());
            return ScreenResult.replace(ScreenSupport.success(
                    theme,
                    "Patient Admitted",
                    "Patient " + admitted.patientId() + " admitted to " + admitted.assignedHospitalId()
                            + " and inserted into the AVL tree.",
                    List.of(
                            "Status: " + admitted.status(),
                            "AVL tree size: " + context.hospitals().activePatientTree().size(),
                            "Hospital beds left: " + context.hospitals()
                                    .findHospital(hospital.hospitalId()).orElseThrow().availableBeds())));
        }, ScreenResult::pop, theme);
    }

    private static TuiScreen searchPatientForm(TuiContext context, TuiTheme theme) {
        return new FormScreen(
                "Search Patient",
                List.of(TextField.optional("query", "Patient ID or Name")),
                form -> {
                    String query = form.text("query");
                    return ScreenResult.push(new TableScreen<>(
                            "Patient Search Results",
                            () -> context.hospitals().searchPatients(query),
                            patientColumns(),
                            patient -> ScreenResult.push(patientDetail(patient, theme)),
                            ScreenResult::pop,
                            theme));
                },
                ScreenResult::pop,
                theme);
    }

    private static TuiScreen patientsTable(TuiContext context, TuiTheme theme) {
        return patientsTable(context, theme, "ID", false);
    }

    private static TuiScreen patientsTable(
            TuiContext context, TuiTheme theme, String sort, boolean descending) {
        return new TableScreen<>(
                "Patients (" + sort + " " + (descending ? "↓" : "↑") + ")",
                () -> {
                    Comparator<Patient> comparator = "NAME".equals(sort)
                            ? Comparator.comparing(Patient::name, String.CASE_INSENSITIVE_ORDER)
                            : Comparator.comparing(Patient::patientId);
                    if (descending) {
                        comparator = comparator.reversed();
                    }
                    return context.hospitals().findAllPatients().stream().sorted(comparator).toList();
                },
                patientColumns(),
                patient -> ScreenResult.push(patientDetail(patient, theme)),
                ScreenResult::pop,
                theme);
    }

    private static TuiScreen updatePatientForm(TuiContext context, TuiTheme theme) {
        List<FormField> fields = List.of(
                new ChoiceField<>("patient", "Patient", true,
                        context.hospitals().findAllPatients(), HospitalScreens::patientLabel),
                TextField.optional("name", "New Name"),
                TextField.optional("severity", "New Severity (1-10)",
                        FormValidators.integerRange(1, 10)));
        return new FormScreen("Update Patient", fields, form -> {
            Patient selected = form.choice("patient");
            Patient updated = context.hospitals().updatePatient(
                    selected.patientId(),
                    form.text("name").isBlank() ? null : form.text("name"),
                    form.text("severity").isBlank()
                            ? selected.severityScore()
                            : Integer.parseInt(form.text("severity").trim()));
            return ScreenResult.replace(ScreenSupport.success(
                    theme,
                    "Patient Updated",
                    "Patient " + updated.patientId() + " was updated.",
                    List.of(
                            "Name: " + updated.name(),
                            "Severity: " + updated.severityScore(),
                            "Status: " + updated.status())));
        }, ScreenResult::pop, theme);
    }

    private static TuiScreen dischargePatientForm(TuiContext context, TuiTheme theme) {
        List<Patient> active = context.hospitals().findAllPatients().stream()
                .filter(patient -> patient.status().isActive())
                .toList();
        ChoiceField<Patient> choice = new ChoiceField<>(
                "patient", "Admitted Patient", true, active, HospitalScreens::patientLabel);
        return new FormScreen("Discharge Patient", List.of(choice), form -> {
            Patient selected = form.choice("patient");
            Patient discharged = context.hospitals().discharge(selected.patientId());
            return ScreenResult.replace(ScreenSupport.success(
                    theme,
                    "Patient Discharged",
                    "Patient " + discharged.patientId() + " was discharged and removed from the AVL tree.",
                    List.of(
                            "Status: " + discharged.status(),
                            "AVL tree size: " + context.hospitals().activePatientTree().size())));
        }, ScreenResult::pop, theme);
    }

    private static TuiScreen bedAvailabilityTable(TuiContext context, TuiTheme theme) {
        return new TableScreen<>(
                "Hospital Bed Availability",
                context.hospitals()::findAllHospitals,
                List.of(
                        TableColumn.of("ID", Hospital::hospitalId),
                        TableColumn.of("Hospital", Hospital::name),
                        TableColumn.of("Area", hospital -> hospital.area().displayName()),
                        TableColumn.of("Available", hospital -> Integer.toString(hospital.availableBeds())),
                        TableColumn.of("Total", hospital -> Integer.toString(hospital.totalBeds())),
                        TableColumn.of("Occupancy", hospital -> TuiFormats.percent(hospital.occupancyRate())),
                        TableColumn.of("Status", hospital -> hospital.status().name())),
                hospital -> ScreenResult.push(hospitalDetail(hospital, theme)),
                ScreenResult::pop,
                theme);
    }

    private static TuiScreen avlInspection(TuiContext context, TuiTheme theme) {
        return new InfoScreen(
                "AVL Tree Inspection",
                () -> {
                    HospitalAVLTree<Patient> tree = context.hospitals().activePatientTree();
                    List<String> lines = new ArrayList<>();
                    lines.add(theme.accent("◆  AVL TREE SUMMARY"));
                    lines.add("Size: " + tree.size()
                            + "   Height: " + tree.height()
                            + "   Valid AVL: " + (tree.isValidAvl() ? "YES" : "NO"));
                    lines.add("");
                    lines.add(theme.violet("◆  TEXTUAL TREE"));
                    appendTree(lines, tree.root(), "", true);
                    lines.add("");
                    lines.add(theme.teal("◆  NODE DETAILS (IN-ORDER)"));
                    lines.add("Patient ID      Height  Balance  Left          Right");
                    for (HospitalAVLTree.Node<Patient> node : tree.nodes()) {
                        lines.add(String.format(Locale.ROOT, "%-15s %-7d %-8d %-13s %s",
                                node.patientId(), node.height(), node.balanceFactor(),
                                node.leftId(), node.rightId()));
                    }
                    return lines;
                },
                ScreenResult::pop,
                theme);
    }

    private static void appendTree(
            List<String> lines, HospitalAVLTree.Node<Patient> node, String prefix, boolean last) {
        if (node == null) {
            return;
        }
        if (node.right() != null) {
            appendTree(lines, node.right(), prefix + (last ? "   " : "│  "), false);
        }
        lines.add(prefix + (last ? "└─ " : "├─ ")
                + node.patientId() + " (h=" + node.height()
                + ", bf=" + node.balanceFactor() + ")");
        if (node.left() != null) {
            appendTree(lines, node.left(), prefix + (last ? "   " : "│  "), true);
        }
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

    private static List<TableColumn<Patient>> patientColumns() {
        return List.of(
                TableColumn.of("ID", Patient::patientId),
                TableColumn.of("Name", Patient::name),
                TableColumn.of("Severity", patient -> Integer.toString(patient.severityScore())),
                TableColumn.of("Hospital", Patient::assignedHospitalId),
                TableColumn.of("Status", patient -> patient.status().name()),
                TableColumn.of("Admitted", patient -> TuiFormats.timestamp(patient.admittedAt())));
    }

    private static TuiScreen hospitalDetail(Hospital hospital, TuiTheme theme) {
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
                theme);
    }

    private static TuiScreen patientDetail(Patient patient, TuiTheme theme) {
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
                theme);
    }

    private static String hospitalLabel(Hospital hospital) {
        return hospital.hospitalId() + "  " + hospital.name()
                + "  (" + hospital.availableBeds() + "/" + hospital.totalBeds() + " beds)";
    }

    private static String patientLabel(Patient patient) {
        return patient.patientId() + "  " + patient.name()
                + "  severity " + patient.severityScore() + "  " + patient.status();
    }
}
