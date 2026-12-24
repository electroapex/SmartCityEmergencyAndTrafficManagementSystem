package com.smartcity.cli.commands.road;

import com.smartcity.cli.ExitCodes;
import com.smartcity.cli.commands.BaseCommand;
import com.smartcity.cli.commands.GroupCommand;
import com.smartcity.cli.commands.options.PagingOptions;
import com.smartcity.cli.formatters.Output;
import com.smartcity.cli.formatters.Table;
import com.smartcity.cli.validation.IdentifierConverter;
import com.smartcity.cli.validation.NonBlankStringConverter;
import com.smartcity.cli.validation.PositiveIntegerConverter;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.RoadStatus;
import com.smartcity.domain.models.Road;
import com.smartcity.persistence.repositories.RoadRepository;
import com.smartcity.services.AmbulanceJourneyService;
import com.smartcity.services.RoadService;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParameterException;
import picocli.CommandLine.Parameters;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.Callable;

@Command(
        name = "road",
        description = "Manage the city road network and its adjacency-list graph.",
        footer = {
                "Examples:",
                "  smartcity road list --status CLOSED",
                "  smartcity road add --from GULBERG --to DHA -d 5.2 -t 14",
                "  smartcity road close R-001 --reason \"Flooding\"",
                "  smartcity road reopen R-001",
                "  smartcity road graph"
        },
        subcommands = {
                RoadCommand.ListCommand.class,
                RoadCommand.Add.class,
                RoadCommand.Close.class,
                RoadCommand.Reopen.class,
                RoadCommand.Graph.class
        })
public final class RoadCommand extends GroupCommand {

    @Command(
            name = "list",
            description = "List road segments and their current state.",
            footer = {
                    "Examples:",
                    "  smartcity road list",
                    "  smartcity road list --status CONGESTED --area GULBERG"
            })
    public static final class ListCommand extends BaseCommand implements Callable<Integer> {

        @Mixin
        private PagingOptions paging;

        @Option(names = {"-s", "--status"}, paramLabel = "STATUS",
                description = "Filter by road status: ${COMPLETION-CANDIDATES}.")
        private RoadStatus status;

        @Option(names = {"-a", "--area"}, paramLabel = "AREA",
                description = "Filter by city area: ${COMPLETION-CANDIDATES}.")
        private CityArea area;

        private final RoadRepository roadRepository;
        private final Output output;

        public ListCommand(RoadRepository roadRepository, Output output) {
            this.roadRepository = Objects.requireNonNull(roadRepository, "roadRepository");
            this.output = Objects.requireNonNull(output, "output");
        }

        @Override
        public Integer call() {
            List<Road> all = roadRepository.findAll();
            List<Road> visible = all.stream()
                    .filter(road -> status == null || road.status() == status)
                    .filter(road -> area == null
                            || road.startArea() == area
                            || road.endArea() == area)
                    .skip(paging.offset())
                    .limit(paging.limit())
                    .toList();

            if (visible.isEmpty()) {
                output.empty(all.isEmpty() ? "roads" : "matching roads");
                return ExitCodes.OK;
            }

            output.heading("Road network");
            Table.Builder table = Table.builder(
                    "ID", "From", "To", "Distance", "Time", "Status", "Traffic", "Direction");
            for (Road road : visible) {
                table.row(
                        road.roadId(),
                        road.startArea().displayName(),
                        road.endArea().displayName(),
                        String.format(Locale.ROOT, "%.1f km", road.distanceKm()),
                        road.travelTimeMinutes() + " min",
                        renderStatus(road.status()),
                        road.hasTrafficWeight()
                                ? String.format(Locale.ROOT, "%.2f", road.trafficWeight())
                                : "-",
                        road.oneWay() ? "one-way" : "two-way");
            }
            output.table(table.build());
            output.println("Showing " + visible.size() + " of " + all.size() + " road(s).");
            return ExitCodes.OK;
        }

        private String renderStatus(RoadStatus value) {
            return switch (value) {
                case OPEN -> output.style().green(value.name());
                case CONGESTED -> output.style().yellow(value.name());
                case CLOSED -> output.style().red(value.name());
                case MAINTENANCE -> output.style().magenta(value.name());
            };
        }
    }

    @Command(
            name = "add",
            description = "Register a road between two Lahore areas.",
            footer = {
                    "Examples:",
                    "  smartcity road add --from GULBERG --to MODEL_TOWN -d 5.2 -t 14",
                    "  smartcity road add --from DHA --to CANTT -d 3.8 -t 11 --one-way --traffic-weight 1.3"
            })
    public static final class Add extends BaseCommand implements Callable<Integer> {

        @Option(names = "--from", required = true, paramLabel = "AREA",
                description = "Starting city area: ${COMPLETION-CANDIDATES}.")
        private CityArea from;

        @Option(names = "--to", required = true, paramLabel = "AREA",
                description = "Destination city area: ${COMPLETION-CANDIDATES}.")
        private CityArea to;

        @Option(names = {"-d", "--distance-km"}, required = true, paramLabel = "KM",
                description = "Road length in kilometers.")
        private double distanceKm;

        @Option(names = {"-t", "--travel-time"}, required = true, paramLabel = "MIN",
                converter = PositiveIntegerConverter.class,
                description = "Estimated travel time in minutes.")
        private int travelTimeMinutes;

        @Option(names = "--type", paramLabel = "TYPE", defaultValue = "Arterial",
                description = "Road type (default: ${DEFAULT-VALUE}).")
        private String roadType;

        @Option(names = "--one-way", description = "Create an explicitly one-way road.")
        private boolean oneWay;

        @Option(names = {"-s", "--status"}, paramLabel = "STATUS", defaultValue = "OPEN",
                description = "Initial road status: ${COMPLETION-CANDIDATES}.")
        private RoadStatus status;

        @Option(names = "--traffic-weight", paramLabel = "WEIGHT",
                description = "Positive traffic multiplier.")
        private Double trafficWeight;

        @Option(names = "-n", paramLabel = "NOTE", description = "Optional note.")
        private String note;

        private final RoadService roads;
        private final Output output;

        public Add(RoadService roads, Output output) {
            this.roads = Objects.requireNonNull(roads, "roads");
            this.output = Objects.requireNonNull(output, "output");
        }

        @Override
        public Integer call() {
            if (from == to) {
                throw new ParameterException(spec.commandLine(), "--from and --to must be different areas");
            }
            Road road = roads.addRoad(
                    from, to, distanceKm, travelTimeMinutes, status,
                    trafficWeight, oneWay, roadType, note);
            output.heading("Road registered");
            java.util.Map<String, String> details = new java.util.LinkedHashMap<>();
            details.put("Road ID", road.roadId());
            details.put("Route", road.startArea().displayName()
                    + (road.oneWay() ? " → " : " ↔ ") + road.endArea().displayName());
            details.put("Distance", String.format(Locale.ROOT, "%.2f km", road.distanceKm()));
            details.put("Travel time", road.travelTimeMinutes() + " min");
            details.put("Status", road.status().name());
            details.put("Direction", road.oneWay() ? "one-way" : "two-way");
            output.keyValues(details);
            return ExitCodes.OK;
        }
    }

    @Command(
            name = "close",
            description = "Close a road to traffic without deleting it.",
            footer = {
                    "Examples:",
                    "  smartcity road close R-001",
                    "  smartcity road close R-001 --reason \"Flooding\""
            })
    public static final class Close extends BaseCommand implements Callable<Integer> {

        @Parameters(index = "0", paramLabel = "ROAD_ID", converter = IdentifierConverter.class,
                description = "Road identifier, for example R-001.")
        private String roadId;

        @Option(names = {"-r", "--reason"}, paramLabel = "TEXT",
                converter = NonBlankStringConverter.class, description = "Reason for closing the road.")
        private String reason;

        private final AmbulanceJourneyService journeys;
        private final Output output;

        public Close(AmbulanceJourneyService journeys, Output output) {
            this.journeys = Objects.requireNonNull(journeys, "journeys");
            this.output = Objects.requireNonNull(output, "output");
        }

        @Override
        public Integer call() {
            AmbulanceJourneyService.ClosureOutcome outcome = journeys.closeRoad(roadId, reason);
            if (outcome.alreadyClosed()) {
                output.warning("Road " + roadId + " is already CLOSED.");
                return ExitCodes.OK;
            }
            output.println("Road " + roadId + " is now CLOSED and excluded from active routing.");
            if (outcome.affectedJourneys() == 0) {
                output.println("No active ambulance journeys were affected.");
            } else {
                output.println("Affected active journeys: " + outcome.affectedJourneys()
                        + " (rerouted " + outcome.reroutedJourneys()
                        + ", unreachable " + outcome.unreachableJourneys() + ")");
                for (AmbulanceJourneyService.RerouteOutcome reroute : outcome.reroutes()) {
                    if (reroute.alternativeFound()) {
                        output.success("Journey " + reroute.journey().journeyId()
                                + " rerouted [" + reroute.journey().assignedAlgorithm().label() + "]: "
                                + String.join(" -> ", reroute.journey().currentRoute())
                                + String.format(Locale.ROOT, " (%.2f km, %d min)",
                                        reroute.journey().totalDistanceKm(),
                                        reroute.journey().totalTravelTimeMinutes()));
                    } else {
                        output.warning("Journey " + reroute.journey().journeyId()
                                + " UNREACHABLE: destination currently unreachable; no alternative route.");
                    }
                }
            }
            return ExitCodes.OK;
        }
    }

    @Command(
            name = "reopen",
            description = "Reopen a closed road for active routing.",
            footer = {
                    "Examples:",
                    "  smartcity road reopen R-001",
                    "  smartcity road reopen R-001 --note \"Repairs complete\""
            })
    public static final class Reopen extends BaseCommand implements Callable<Integer> {

        @Parameters(index = "0", paramLabel = "ROAD_ID", converter = IdentifierConverter.class,
                description = "Road identifier, for example R-001.")
        private String roadId;

        @Option(names = {"-n", "--note"}, paramLabel = "TEXT",
                converter = NonBlankStringConverter.class, description = "Reopening note.")
        private String note;

        private final AmbulanceJourneyService journeys;
        private final Output output;

        public Reopen(AmbulanceJourneyService journeys, Output output) {
            this.journeys = Objects.requireNonNull(journeys, "journeys");
            this.output = Objects.requireNonNull(output, "output");
        }

        @Override
        public Integer call() {
            AmbulanceJourneyService.ReopenOutcome outcome = journeys.reopenRoad(roadId, note);
            if (outcome.alreadyOpen()) {
                output.warning("Road " + roadId + " is already OPEN.");
                return ExitCodes.OK;
            }
            output.println("Road " + roadId + " is now OPEN and restored to active routing.");
            if (outcome.restored().isEmpty() && outcome.stillUnreachable().isEmpty()) {
                output.println("No unreachable ambulance journeys needed restoration.");
            } else {
                output.println("Unreachable journeys restored: " + outcome.restored().size()
                        + ", still unreachable: " + outcome.stillUnreachable().size());
                for (AmbulanceJourneyService.RerouteOutcome restored : outcome.restored()) {
                    output.success("Journey " + restored.journey().journeyId()
                            + " route restored: "
                            + String.join(" -> ", restored.journey().currentRoute()));
                }
                for (com.smartcity.domain.models.AmbulanceJourney journey : outcome.stillUnreachable()) {
                    output.warning("Journey " + journey.journeyId()
                            + " is still UNREACHABLE because other roads remain closed.");
                }
            }
            return ExitCodes.OK;
        }
    }

    @Command(
            name = "graph",
            description = "Display the stored adjacency list of the city road graph.",
            footer = {
                    "Examples:",
                    "  smartcity road graph"
            })
    public static final class Graph extends BaseCommand implements Callable<Integer> {

        private final RoadService roads;
        private final Output output;

        public Graph(RoadService roads, Output output) {
            this.roads = Objects.requireNonNull(roads, "roads");
            this.output = Objects.requireNonNull(output, "output");
        }

        @Override
        public Integer call() {
            output.heading("Road graph adjacency list");
            for (String line : roads.adjacencyLines()) {
                output.println(line);
            }
            return ExitCodes.OK;
        }
    }
}
