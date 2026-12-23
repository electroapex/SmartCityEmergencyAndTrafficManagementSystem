package com.smartcity.cli.commands.hospital;

import com.smartcity.cli.ExitCodes;
import com.smartcity.cli.commands.BaseCommand;
import com.smartcity.cli.commands.GroupCommand;
import com.smartcity.cli.commands.PlannedCommand;
import com.smartcity.cli.commands.options.PagingOptions;
import com.smartcity.cli.formatters.Output;
import com.smartcity.cli.formatters.Table;
import com.smartcity.cli.validation.IdentifierConverter;
import com.smartcity.cli.validation.NonBlankStringConverter;
import com.smartcity.cli.validation.NonNegativeIntegerConverter;
import com.smartcity.cli.validation.PositiveIntegerConverter;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.models.Hospital;
import com.smartcity.domain.models.Patient;
import com.smartcity.persistence.repositories.HospitalRepository;
import com.smartcity.services.HospitalAdmissionService;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParameterException;
import picocli.CommandLine.Parameters;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;

@Command(
        name = "hospital",
        description = "Manage hospitals, patients and bed capacity.",
        footer = {
                "Examples:",
                "  smartcity hospital add -n \"City General\" -a GULBERG -b 120",
                "  smartcity hospital list --area GULBERG",
                "  smartcity hospital search General",
                "  smartcity hospital patient -H H1 -p P1 -a ADMIT",
                "  smartcity hospital beds --hospital H1"
        },
        subcommands = {
                HospitalCommand.Add.class,
                HospitalCommand.ListCommand.class,
                HospitalCommand.Search.class,
                HospitalCommand.PatientCommand.class,
                HospitalCommand.Beds.class
        })
public final class HospitalCommand extends GroupCommand {

    @Command(
            name = "add",
            description = "Register a hospital and its capacity.",
            footer = {
                    "Examples:",
                    "  smartcity hospital add --name \"City General\" --area GULBERG --beds 120",
                    "  smartcity hospital add -n Harbor -a ANARKALI -b 30 --emergency"
            })
    public static final class Add extends PlannedCommand {

        @Option(names = {"-n", "--name"}, required = true, paramLabel = "NAME",
                converter = NonBlankStringConverter.class, description = "Hospital name.")
        private String name;

        @Option(names = {"-a", "--area"}, required = true, paramLabel = "AREA",
                description = "City area: ${COMPLETION-CANDIDATES}.")
        private CityArea area;

        @Option(names = {"-b", "--beds"}, required = true, paramLabel = "N",
                converter = PositiveIntegerConverter.class, description = "Total bed capacity.")
        private int beds;

        @Option(names = "--contact", paramLabel = "TEXT",
                converter = NonBlankStringConverter.class, description = "Contact phone or email.")
        private String contact;

        @Option(names = "--emergency", description = "Mark the hospital as having an emergency department.")
        private boolean emergencyDepartment;
    }

    @Command(
            name = "list",
            description = "List registered hospitals.",
            footer = {
                    "Examples:",
                    "  smartcity hospital list",
                    "  smartcity hospital list --area JOHAR_TOWN --min-beds 50 --limit 5"
            })
    public static final class ListCommand extends BaseCommand implements Callable<Integer> {

        @Mixin
        private PagingOptions paging;

        @Option(names = {"-a", "--area"}, paramLabel = "AREA",
                description = "Filter by city area: ${COMPLETION-CANDIDATES}.")
        private CityArea area;

        @Option(names = "--min-beds", paramLabel = "N", converter = NonNegativeIntegerConverter.class,
                description = "Only hospitals with at least this many total beds.")
        private int minimumBeds;

        private final HospitalRepository hospitalRepository;
        private final Output output;

        public ListCommand(HospitalRepository hospitalRepository, Output output) {
            this.hospitalRepository = Objects.requireNonNull(hospitalRepository, "hospitalRepository");
            this.output = Objects.requireNonNull(output, "output");
        }

        @Override
        public Integer call() {
            List<Hospital> all = hospitalRepository.findAll();
            List<Hospital> visible = all.stream()
                    .filter(hospital -> area == null || hospital.area() == area)
                    .filter(hospital -> hospital.totalBeds() >= minimumBeds)
                    .skip(paging.offset())
                    .limit(paging.limit())
                    .toList();

            if (visible.isEmpty()) {
                output.empty(all.isEmpty() ? "hospitals" : "matching hospitals");
                return ExitCodes.OK;
            }

            output.heading("Hospitals");
            Table.Builder table = Table.builder(
                    "ID", "Name", "Area", "Beds", "Emergency", "Status", "Contact");
            for (Hospital hospital : visible) {
                table.row(
                        hospital.hospitalId(),
                        hospital.name(),
                        hospital.area().displayName(),
                        hospital.availableBeds() + "/" + hospital.totalBeds(),
                        Integer.toString(hospital.emergencyCapacity()),
                        hospital.status().name(),
                        hospital.contactNumber());
            }
            output.table(table.build());
            output.println("Showing " + visible.size() + " of " + all.size() + " hospital(s).");
            return ExitCodes.OK;
        }
    }

    @Command(
            name = "search",
            description = "Find hospitals by name, area or capacity.",
            footer = {
                    "Examples:",
                    "  smartcity hospital search \"General\"",
                    "  smartcity hospital search clinic --area ANARKALI"
            })
    public static final class Search extends PlannedCommand {

        @Parameters(index = "0", paramLabel = "QUERY", converter = NonBlankStringConverter.class,
                description = "Name or keyword to search for.")
        private String query;

        @Option(names = {"-a", "--area"}, paramLabel = "AREA",
                description = "Restrict search to a city area: ${COMPLETION-CANDIDATES}.")
        private CityArea area;

        @Mixin
        private PagingOptions paging;
    }

    @Command(
            name = "patient",
            description = "Admit, transfer or discharge a patient.",
            footer = {
                    "Examples:",
                    "  smartcity hospital patient -H H1 -p P1 -a ADMIT",
                    "  smartcity hospital patient -H H1 -p P1 -a TRANSFER --to-hospital H2"
            })
    public static final class PatientCommand extends BaseCommand implements Callable<Integer> {

        @Option(names = {"-H", "--hospital"}, required = true, paramLabel = "HOSPITAL_ID",
                converter = IdentifierConverter.class, description = "Current hospital identifier.")
        private String hospitalId;

        @Option(names = {"-p", "--patient"}, required = true, paramLabel = "PATIENT_ID",
                converter = IdentifierConverter.class, description = "Patient identifier.")
        private String patientId;

        @Option(names = {"-a", "--action"}, required = true, paramLabel = "ACTION",
                description = "Patient action: ${COMPLETION-CANDIDATES}.")
        private PatientAction action;

        @Option(names = "--to-hospital", paramLabel = "HOSPITAL_ID",
                converter = IdentifierConverter.class, description = "Destination hospital for TRANSFER.")
        private String toHospitalId;

        private final HospitalAdmissionService hospitalAdmissionService;
        private final Output output;

        public PatientCommand(
                HospitalAdmissionService hospitalAdmissionService,
                Output output) {
            this.hospitalAdmissionService = Objects.requireNonNull(
                    hospitalAdmissionService, "hospitalAdmissionService");
            this.output = Objects.requireNonNull(output, "output");
        }

        @Override
        public Integer call() {
            if (action == PatientAction.TRANSFER && toHospitalId == null) {
                throw new ParameterException(spec.commandLine(),
                        "--to-hospital is required when --action is TRANSFER");
            }
            if (action != PatientAction.TRANSFER && toHospitalId != null) {
                throw new ParameterException(spec.commandLine(),
                        "--to-hospital is only valid when --action is TRANSFER");
            }

            Patient patient = switch (action) {
                case ADMIT -> hospitalAdmissionService.admit(hospitalId, patientId);
                case DISCHARGE -> hospitalAdmissionService.discharge(hospitalId, patientId);
                case TRANSFER -> hospitalAdmissionService.transfer(
                        hospitalId, toHospitalId, patientId);
            };

            output.heading("Patient " + action.name().toLowerCase(Locale.ROOT) + " completed");
            Map<String, String> values = new LinkedHashMap<>();
            values.put("Patient", patient.patientId());
            values.put("Name", patient.name());
            values.put("Severity", Integer.toString(patient.severityScore()));
            values.put("Status", patient.status().name());
            values.put("Hospital", patient.assignedHospitalId());
            output.keyValues(values);
            return ExitCodes.OK;
        }
    }

    @Command(
            name = "beds",
            description = "Inspect and update hospital bed availability.",
            footer = {
                    "Examples:",
                    "  smartcity hospital beds --hospital H-001",
                    "  smartcity hospital beds --hospital H-001 --set 12"
            })
    public static final class Beds extends PlannedCommand {

        @Option(names = {"-H", "--hospital"}, required = true, paramLabel = "HOSPITAL_ID",
                converter = IdentifierConverter.class, description = "Hospital identifier.")
        private String hospitalId;

        @Option(names = "--set", paramLabel = "N", converter = NonNegativeIntegerConverter.class,
                description = "Set the number of available beds.")
        private Integer availableBeds;

        @Option(names = "--ward", paramLabel = "NAME", converter = NonBlankStringConverter.class,
                description = "Restrict the operation to one ward.")
        private String ward;
    }

    public enum PatientAction {
        ADMIT,
        DISCHARGE,
        TRANSFER
    }
}
