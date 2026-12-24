package com.smartcity.cli.commands.interactive;

import com.smartcity.algorithms.RouteAlgorithm;
import com.smartcity.algorithms.RouteObjective;
import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.cli.interactive.KeyStroke;
import com.smartcity.cli.interactive.TerminalKey;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.EmergencyPriority;
import com.smartcity.domain.enums.JourneyStatus;
import com.smartcity.domain.enums.RoadStatus;
import com.smartcity.domain.models.AmbulanceJourney;
import com.smartcity.domain.models.EmergencyCall;
import com.smartcity.domain.models.Hospital;
import com.smartcity.domain.models.Road;
import com.smartcity.services.AmbulanceJourneyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReroutingScreensTest {

    @TempDir
    Path tempDirectory;

    private final TuiTheme plain = new TuiTheme(false);
    private TuiContext context;
    private AmbulanceJourneyService journeys;
    private Hospital hospital;
    private Road first;
    private Road second;

    @BeforeEach
    void setUp() {
        TuiTestContext.Harness harness = TuiTestContext.create(tempDirectory);
        context = harness.context();
        journeys = harness.journeys();
        hospital = context.hospitals().registerHospital(
                "Johar Hospital", CityArea.JOHAR_TOWN, 20, 5, "042-1234567");
        first = context.roads().add(CityArea.GULBERG, CityArea.MODEL_TOWN, 5.0, 10, false, null);
        second = context.roads().add(CityArea.MODEL_TOWN, CityArea.JOHAR_TOWN, 4.0, 8, false, null);
        context.roads().add(CityArea.GULBERG, CityArea.CANTT, 6.0, 12, false, null);
        context.roads().add(CityArea.CANTT, CityArea.JOHAR_TOWN, 5.0, 10, false, null);
        context.roads().add(CityArea.DHA, CityArea.CANTT, 3.0, 6, false, null);
    }

    private EmergencyCall call(String name) {
        return context.dispatches().addCall(
                name, "0300-1234567", "Chest pain", "Main St", EmergencyPriority.CRITICAL);
    }

    private AmbulanceJourney plan(String callId, CityArea from, RouteAlgorithm algorithm) {
        return journeys.planJourney(callId, from, hospital.hospitalId(), algorithm,
                RouteObjective.SHORTEST_DISTANCE);
    }

    @Test
    void closureManagementScreenShowsRoadFieldsAndOptions() {
        EmergencyCall call = call("Ali");
        plan(call.callId(), CityArea.GULBERG, RouteAlgorithm.DIJKSTRA);

        List<String> body = ClosureScreens.menu(context, plain).body(118, 40);
        String rendered = String.join("\n", body);

        assertTrue(rendered.contains("ROAD CLOSURE MANAGEMENT"));
        assertTrue(rendered.contains("Closed: 0"));
        assertTrue(rendered.contains("Active journeys: 1"));
        assertTrue(rendered.contains("Road ID"));
        assertTrue(rendered.contains("Starting Area"));
        assertTrue(rendered.contains("Destination Area"));
        assertTrue(rendered.contains("Current Status"));
        assertTrue(rendered.contains("Distance"));
        assertTrue(rendered.contains("Active Journeys Affected"));
        assertTrue(rendered.contains("R-001"));
        assertTrue(rendered.contains("Gulberg"));
        assertTrue(rendered.contains("Model Town"));
        assertTrue(rendered.contains("OPEN"));
        assertTrue(rendered.contains("5.00 km"));
        assertTrue(rendered.contains("Close Road"));
        assertTrue(rendered.contains("Reopen Road"));
        assertTrue(rendered.contains("View Closed Roads"));
        assertTrue(rendered.contains("View Affected Journeys"));
        assertTrue(rendered.contains("Return to Road Management"));
        assertEquals(5, body.stream().filter(line -> List.of(
                "[CLS]", "[OPN]", "[LIST]", "[JRN]", "[ ← ]")
                .stream().anyMatch(line::contains)).count());
    }

    @Test
    void closingAffectedRoadRequiresConfirmationAndReroutes() {
        EmergencyCall call = call("Ali");
        AmbulanceJourney journey = plan(call.callId(), CityArea.GULBERG, RouteAlgorithm.DIJKSTRA);

        ScreenResult pending = ClosureScreens.closeWithConfirmation(
                context, first, "Flooding", plain);
        ScreenResult.Replace replace = assertInstanceOf(ScreenResult.Replace.class, pending);
        TuiScreen confirmation = replace.screen();
        String confirmationText = String.join("\n", confirmation.body(118, 30));
        assertEquals("Confirm Road Closure", confirmation.title());
        assertTrue(confirmationText.contains("affects 1 active ambulance journey"));
        assertTrue(confirmationText.contains("J-001"));
        assertTrue(confirmationText.contains("Close & Reroute"));
        assertEquals(JourneyStatus.PLANNED,
                journeys.findById(journey.journeyId()).orElseThrow().status());

        ScreenResult confirmed = confirmation.handle(KeyStroke.character('y'));
        ScreenResult.Replace notified = assertInstanceOf(ScreenResult.Replace.class, confirmed);
        String notificationText = String.join("\n", notified.screen().body(118, 40));
        assertTrue(notified.screen().title().contains("Road Closed"));
        assertTrue(notificationText.contains("Rerouted: 1"));
        assertTrue(notificationText.contains("J-001"));
        assertTrue(notificationText.contains("Cantt"));
        assertTrue(notificationText.contains("Alternative route") || notificationText.contains("rerouted"));

        AmbulanceJourney updated = journeys.findById(journey.journeyId()).orElseThrow();
        assertEquals(List.of("GULBERG", "CANTT", "JOHAR_TOWN"), updated.currentRoute());
        assertEquals(11.0, updated.totalDistanceKm());
        assertEquals(22, updated.totalTravelTimeMinutes());
        assertEquals(RoadStatus.CLOSED, context.roads().findById(first.roadId()).orElseThrow().status());
        assertEquals(1, journeys.reroutingHistory().size());
    }

    @Test
    void closingUnusedRoadNeedsNoConfirmation() {
        EmergencyCall call = call("Ali");
        AmbulanceJourney journey = plan(call.callId(), CityArea.GULBERG, RouteAlgorithm.DIJKSTRA);
        Road unused = context.roads().findAll().stream()
                .filter(road -> road.startArea() == CityArea.DHA)
                .findFirst().orElseThrow();

        ScreenResult result = ClosureScreens.closeWithConfirmation(context, unused, "", plain);
        ScreenResult.Replace replace = assertInstanceOf(ScreenResult.Replace.class, result);
        String text = String.join("\n", replace.screen().body(118, 30));
        assertEquals("Road Closed", replace.screen().title());
        assertTrue(text.contains("Affected active journeys: 0"));
        assertEquals(journey.currentRoute(),
                journeys.findById(journey.journeyId()).orElseThrow().currentRoute());
        assertTrue(journeys.reroutingHistory().isEmpty());
    }

    @Test
    void unreachableClosureIsReportedAndShownOnClosureAndJourneyScreens() {
        Road onlyLink = context.roads().add(
                CityArea.SHAHDARA, CityArea.JOHAR_TOWN, 8.0, 16, false, null);
        EmergencyCall call = call("Sara");
        AmbulanceJourney journey = plan(call.callId(), CityArea.SHAHDARA, RouteAlgorithm.ASTAR);

        ScreenResult pending = ClosureScreens.closeWithConfirmation(
                context, onlyLink, "Bridge collapse", plain);
        TuiScreen confirmation = ((ScreenResult.Replace) pending).screen();
        ScreenResult confirmed = confirmation.handle(KeyStroke.character('y'));
        ScreenResult.Replace notified = assertInstanceOf(ScreenResult.Replace.class, confirmed);
        String notification = String.join("\n", notified.screen().body(118, 40));
        assertTrue(notified.screen().title().contains("Some Journeys Unreachable"));
        assertTrue(notification.contains("UNREACHABLE"));
        assertTrue(notification.contains("destination currently unreachable"));

        AmbulanceJourney updated = journeys.findById(journey.journeyId()).orElseThrow();
        assertEquals(JourneyStatus.REROUTING, updated.status());
        assertTrue(updated.unreachable());

        String affected = String.join("\n",
                ClosureScreens.affectedJourneysTable(context, plain).body(118, 34));
        assertTrue(affected.contains("AFFECTED JOURNEYS"));
        assertTrue(affected.contains(journey.journeyId()));
        assertTrue(affected.contains("REROUTING"));

        String closed = String.join("\n",
                ClosureScreens.closedRoadsTable(context, plain).body(118, 34));
        assertTrue(closed.contains(onlyLink.roadId()));
        assertTrue(closed.contains("CLOSED"));

        String detail = String.join("\n",
                JourneyScreens.journeyDetail(context, journey.journeyId(), plain).body(118, 40));
        assertTrue(detail.contains("UNREACHABLE"));
        assertTrue(detail.contains("destination currently unreachable")
                || detail.contains("Destination currently unreachable"));
        assertTrue(detail.contains("RR-000001"));
    }

    @Test
    void reopenNotificationReportsRestoredJourneys() {
        Road onlyLink = context.roads().add(
                CityArea.SHAHDARA, CityArea.JOHAR_TOWN, 8.0, 16, false, null);
        EmergencyCall call = call("Sara");
        AmbulanceJourney journey = plan(call.callId(), CityArea.SHAHDARA, RouteAlgorithm.DIJKSTRA);
        journeys.closeRoad(onlyLink.roadId(), "Collapse");

        ScreenResult result = ClosureScreens.reopenAndNotify(
                context, onlyLink.roadId(), "Fixed", plain);
        ScreenResult.Replace replace = assertInstanceOf(ScreenResult.Replace.class, result);
        String text = String.join("\n", replace.screen().body(118, 40));
        assertTrue(replace.screen().title().contains("Road Reopened"));
        assertTrue(replace.screen().title().contains("Journeys Restored"));
        assertTrue(text.contains("Unreachable journeys restored: 1"));
        assertEquals(JourneyStatus.IN_PROGRESS,
                journeys.findById(journey.journeyId()).orElseThrow().status());
        assertEquals(2, journeys.reroutingHistory().size());
    }

    @Test
    void planFormCreatesJourneyAndJourneyListShowsRequiredColumns() {
        EmergencyCall call = call("Ali");
        TuiScreen form = JourneyScreens.planForm(context, plain);
        String formText = String.join("\n", form.body(118, 32));
        for (String field : List.of("Emergency Call", "Starting Area", "Destination Hospital",
                "Assigned Algorithm", "Optimization Objective")) {
            assertTrue(formText.contains(field), () -> "missing form field: " + field);
        }
        assertTrue(formText.contains("Gulberg [GULBERG]"));
        assertTrue(formText.contains("Johar Hospital [H-001]"));

        ScreenResult result = null;
        for (int index = 0; index < 6; index++) {
            result = form.handle(index == 5
                    ? KeyStroke.of(TerminalKey.ENTER)
                    : KeyStroke.of(TerminalKey.ENTER));
            if (result instanceof ScreenResult.Replace) {
                break;
            }
        }
        ScreenResult.Replace replaced = assertInstanceOf(ScreenResult.Replace.class, result);
        String notification = String.join("\n", replaced.screen().body(118, 40));
        assertEquals("Ambulance Journey Planned", replaced.screen().title());
        assertTrue(notification.contains("J-001"));
        assertEquals(1, journeys.activeJourneys().size());
        assertEquals(call.callId(), journeys.activeJourneys().get(0).emergencyCallId());

        List<String> listBody = JourneyScreens.journeysScreen(context, plain).body(118, 34);
        String list = String.join("\n", listBody);
        for (String column : List.of("Journey ID", "Emergency", "Area",
                "Destination", "Algorithm", "Route", "Status", "ETA")) {
            assertTrue(list.contains(column), () -> "missing journey column: " + column);
        }
        assertTrue(list.contains("J-001"));
        assertTrue(list.contains(call.callId()));
        assertTrue(list.contains("Johar"));
        assertTrue(list.contains("Dijkstra"));
        assertTrue(list.contains("PLANNED"));
    }

    @Test
    void journeyDetailShowsRouteRerouteHistoryAndActions() {
        EmergencyCall call = call("Ali");
        AmbulanceJourney journey = plan(call.callId(), CityArea.GULBERG, RouteAlgorithm.DIJKSTRA);
        journeys.closeRoad(first.roadId(), "Flooding");

        String detail = String.join("\n",
                JourneyScreens.journeyDetail(context, journey.journeyId(), plain).body(118, 40));

        assertTrue(detail.contains("AMBULANCE JOURNEY — J-001"));
        assertTrue(detail.contains(call.callId()));
        assertTrue(detail.contains("Johar Hospital"));
        assertTrue(detail.contains("Current route:"));
        assertTrue(detail.contains("Gulberg"));
        assertTrue(detail.contains("Cantt"));
        assertTrue(detail.contains("Johar Town"));
        assertTrue(detail.contains("R-003"));
        assertTrue(detail.contains("R-004"));
        assertTrue(detail.contains("Rerouting history (1 events):"));
        assertTrue(detail.contains("RR-000001"));
        assertTrue(detail.contains("R-001"));
        assertTrue(detail.contains("Start Journey"));
        assertTrue(detail.contains("Simulate Road Closure on This Journey"));
        assertTrue(detail.contains("Complete Journey"));
        assertTrue(detail.contains("Cancel Journey"));
        assertTrue(detail.contains("View Rerouting History for This Journey"));
    }

    @Test
    void reroutingHistoryFilterAndTableShowEvents() {
        EmergencyCall call = call("Ali");
        AmbulanceJourney journey = plan(call.callId(), CityArea.GULBERG, RouteAlgorithm.DIJKSTRA);
        journeys.closeRoad(first.roadId(), "Flooding");

        TuiScreen filterForm = JourneyScreens.historyFilterForm(context, plain);
        String formText = String.join("\n", filterForm.body(118, 30));
        assertTrue(formText.contains("Journey"));
        assertTrue(formText.contains("Outcome"));
        assertTrue(formText.contains("Algorithm"));
        assertTrue(formText.contains("Responsible Road"));
        assertTrue(formText.contains("All journeys"));
        assertTrue(formText.contains("All outcomes"));
        ScreenResult filtered = null;
        for (int index = 0; index < 5; index++) {
            filtered = filterForm.handle(KeyStroke.of(TerminalKey.ENTER));
            if (filtered instanceof ScreenResult.Replace) {
                break;
            }
        }
        ScreenResult.Replace replace = assertInstanceOf(ScreenResult.Replace.class, filtered);
        String table = String.join("\n", replace.screen().body(118, 36));
        for (String column : List.of("Time", "Journey", "Road", "Previous Route",
                "New Route", "Reason", "Algorithm", "Outcome")) {
            assertTrue(table.contains(column), () -> "missing history column: " + column);
        }
        assertTrue(table.contains(journey.journeyId()));
        assertTrue(table.contains("R-001"));
        assertTrue(table.contains("Cantt"));
        assertTrue(table.contains("FOUND"));
        assertTrue(table.contains("Dijkstra"));
        assertTrue(table.contains("Road R-001"));
        ScreenResult detail = replace.screen().handle(KeyStroke.of(TerminalKey.ENTER));
        ScreenResult.Push pushed = assertInstanceOf(ScreenResult.Push.class, detail);
        String eventDetail = String.join("\n", pushed.screen().body(118, 40));
        assertTrue(eventDetail.contains("Flooding"));
        assertTrue(eventDetail.contains("Responsible road: R-001"));
        assertTrue(eventDetail.contains("Dijkstra"));

        TuiScreen singleJourneyScreen = JourneyScreens.historyTable(
                context,
                new AmbulanceJourneyService.ReroutingFilter(
                        journey.journeyId(), Boolean.TRUE, RouteAlgorithm.DIJKSTRA,
                        first.roadId()),
                plain);
        String singleJourney = String.join("\n", singleJourneyScreen.body(118, 36));
        assertTrue(singleJourney.contains("R-001"));
        assertTrue(singleJourney.contains("FOUND"));
        ScreenResult.Push singleDetail = assertInstanceOf(ScreenResult.Push.class,
                singleJourneyScreen.handle(KeyStroke.of(TerminalKey.ENTER)));
        assertTrue(String.join("\n", singleDetail.screen().body(118, 40))
                .contains("Event ID:         RR-000001"));
    }

    @Test
    void simulationScreenComparesOldAndNewRoutesAndIsClearlyMarked() throws Exception {
        EmergencyCall call = call("Ali");
        AmbulanceJourney journey = plan(call.callId(), CityArea.GULBERG, RouteAlgorithm.DIJKSTRA);
        byte[] journeysBefore = java.nio.file.Files.readAllBytes(
                tempDirectory.resolve("data/ambulances/ambulance_journeys.json"));

        String journeyForm = String.join("\n",
                JourneyScreens.simulateJourneyForm(context, plain).body(118, 30));
        assertTrue(journeyForm.contains("Active Journey"));
        assertTrue(journeyForm.contains(journey.journeyId()));

        TuiScreen roadFormScreen = JourneyScreens.simulateRoadForm(
                context, journey.journeyId(), plain);
        String roadForm = String.join("\n", roadFormScreen.body(118, 30));
        assertTrue(roadForm.contains("Road on Route"));
        assertTrue(roadForm.contains(first.roadId()));
        roadFormScreen.handle(KeyStroke.of(TerminalKey.RIGHT));
        assertTrue(String.join("\n", roadFormScreen.body(118, 30)).contains(second.roadId()));

        AmbulanceJourneyService.SimulationResult result = journeys.simulateClosure(
                journey.journeyId(), first.roadId(), "Simulated flooding");
        List<String> body = JourneyScreens.simulationResultScreen(context, result, plain)
                .body(118, 40);
        String rendered = String.join("\n", body);

        assertTrue(rendered.contains("SIMULATION ONLY"));
        assertTrue(rendered.contains("No roads, journeys or rerouting history were modified"));
        assertTrue(rendered.contains("OLD ROUTE"));
        assertTrue(rendered.contains("NEW ROUTE"));
        assertTrue(rendered.contains("Gulberg"));
        assertTrue(rendered.contains("Model Town"));
        assertTrue(rendered.contains("Cantt"));
        assertTrue(rendered.contains("9.00 km"));
        assertTrue(rendered.contains("11.00 km"));
        assertTrue(rendered.contains("Simulated flooded") || rendered.contains("Simulated flooding"));
        assertTrue(rendered.contains("Simulate Another Road on This Journey"));
        assertTrue(rendered.contains("Back to Previous Screen"));
        assertTrue(java.util.Arrays.equals(journeysBefore, java.nio.file.Files.readAllBytes(
                tempDirectory.resolve("data/ambulances/ambulance_journeys.json"))));
        assertEquals(journey.currentRoute(),
                journeys.findById(journey.journeyId()).orElseThrow().currentRoute());
    }

    @Test
    void simulationResultScreenReportsUnreachableDestination() {
        Road onlyLink = context.roads().add(
                CityArea.SHAHDARA, CityArea.JOHAR_TOWN, 8.0, 16, false, null);
        EmergencyCall call = call("Sara");
        AmbulanceJourney journey = plan(call.callId(), CityArea.SHAHDARA, RouteAlgorithm.ASTAR);

        AmbulanceJourneyService.SimulationResult result = journeys.simulateClosure(
                journey.journeyId(), onlyLink.roadId(), "");
        String rendered = String.join("\n",
                JourneyScreens.simulationResultScreen(context, result, plain).body(118, 40));

        assertTrue(rendered.contains("SIMULATION ONLY"));
        assertTrue(rendered.contains("UNREACHABLE"));
        assertTrue(rendered.contains("No alternative route exists in this simulated network state"));
        assertTrue(rendered.contains("Persisted road status, journey routes and rerouting history are unchanged"));
    }
}
