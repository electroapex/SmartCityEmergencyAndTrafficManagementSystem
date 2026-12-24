package com.smartcity.services;

import com.smartcity.algorithms.CityRoadGraph;
import com.smartcity.algorithms.RouteAlgorithm;
import com.smartcity.algorithms.RouteObjective;
import com.smartcity.common.exceptions.DomainRuleException;
import com.smartcity.common.exceptions.EntityNotFoundException;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.EmergencyPriority;
import com.smartcity.domain.enums.EmergencyStatus;
import com.smartcity.domain.enums.JourneyStatus;
import com.smartcity.domain.enums.RoadStatus;
import com.smartcity.domain.models.AmbulanceJourney;
import com.smartcity.domain.models.EmergencyCall;
import com.smartcity.domain.models.Hospital;
import com.smartcity.domain.models.ReroutingEvent;
import com.smartcity.domain.models.Road;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.JsonMapperFactory;
import com.smartcity.persistence.json.StorageInitializer;
import com.smartcity.persistence.json.StorageLayout;
import com.smartcity.persistence.repositories.AmbulanceJourneyRepository;
import com.smartcity.persistence.repositories.AreaRepository;
import com.smartcity.persistence.repositories.EmergencyRepository;
import com.smartcity.persistence.repositories.HospitalRepository;
import com.smartcity.persistence.repositories.JsonAmbulanceJourneyRepository;
import com.smartcity.persistence.repositories.JsonAreaRepository;
import com.smartcity.persistence.repositories.JsonEmergencyRepository;
import com.smartcity.persistence.repositories.JsonHospitalRepository;
import com.smartcity.persistence.repositories.JsonPatientRepository;
import com.smartcity.persistence.repositories.JsonReroutingHistoryRepository;
import com.smartcity.persistence.repositories.JsonRoadHistoryRepository;
import com.smartcity.persistence.repositories.JsonRoadRepository;
import com.smartcity.persistence.repositories.PatientRepository;
import com.smartcity.persistence.repositories.ReroutingHistoryRepository;
import com.smartcity.persistence.repositories.RoadHistoryRepository;
import com.smartcity.persistence.repositories.RoadRepository;
import com.smartcity.services.AmbulanceJourneyService.ClosureOutcome;
import com.smartcity.services.AmbulanceJourneyService.ReopenOutcome;
import com.smartcity.services.AmbulanceJourneyService.ReroutingFilter;
import com.smartcity.services.AmbulanceJourneyService.RerouteOutcome;
import com.smartcity.services.AmbulanceJourneyService.RoadUpdateOutcome;
import com.smartcity.services.AmbulanceJourneyService.SimulationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AmbulanceJourneyServiceTest {

    @TempDir
    Path tempDirectory;

    private StorageLayout layout;
    private JsonFileStore store;
    private EmergencyRepository emergencyRepo;
    private HospitalRepository hospitalRepo;
    private PatientRepository patientRepo;
    private AreaRepository areaRepo;
    private RoadRepository roadRepo;
    private RoadHistoryRepository roadHistoryRepo;
    private AmbulanceJourneyRepository journeyRepo;
    private ReroutingHistoryRepository reroutingRepo;

    private EmergencyDispatchService dispatches;
    private HospitalService hospitals;
    private RoadService roads;
    private RouteService routes;
    private AmbulanceJourneyService journeys;
    private Hospital hospital;
    private Road primaryFirst;
    private Road primarySecond;

    @BeforeEach
    void setUp() {
        layout = new StorageLayout(tempDirectory.resolve("data"));
        store = new JsonFileStore(JsonMapperFactory.create());
        new StorageInitializer(layout, store).initialize();
        emergencyRepo = new JsonEmergencyRepository(store, layout);
        hospitalRepo = new JsonHospitalRepository(store, layout);
        patientRepo = new JsonPatientRepository(store, layout);
        areaRepo = new JsonAreaRepository(store, layout);
        roadRepo = new JsonRoadRepository(store, layout);
        roadHistoryRepo = new JsonRoadHistoryRepository(store, layout);
        journeyRepo = new JsonAmbulanceJourneyRepository(store, layout);
        reroutingRepo = new JsonReroutingHistoryRepository(store, layout);

        EmergencyService emergencyService = new EmergencyService(emergencyRepo);
        dispatches = new EmergencyDispatchService(emergencyService);
        hospitals = new HospitalService(hospitalRepo, patientRepo);
        roads = new RoadService(roadRepo, areaRepo, roadHistoryRepo);
        routes = new RouteService(roads);
        journeys = new AmbulanceJourneyService(
                roads, routes, dispatches, hospitals, journeyRepo, reroutingRepo);

        hospital = hospitals.registerHospital(
                "Johar Hospital", CityArea.JOHAR_TOWN, 20, 5, "042-1234567");
        primaryFirst = roads.add(CityArea.GULBERG, CityArea.MODEL_TOWN, 5.0, 10, false, null);
        primarySecond = roads.add(CityArea.MODEL_TOWN, CityArea.JOHAR_TOWN, 4.0, 8, false, null);
        roads.add(CityArea.GULBERG, CityArea.CANTT, 6.0, 12, false, null);
        roads.add(CityArea.CANTT, CityArea.JOHAR_TOWN, 5.0, 10, false, null);
        roads.add(CityArea.DHA, CityArea.CANTT, 3.0, 6, false, null);
    }

    private EmergencyCall call(String name) {
        return dispatches.addCall(name, "0300-1234567", "Chest pain", "Main St",
                EmergencyPriority.CRITICAL);
    }

    private AmbulanceJourney plan(String callId, CityArea from, RouteAlgorithm algorithm) {
        return journeys.planJourney(callId, from, hospital.hospitalId(), algorithm,
                RouteObjective.SHORTEST_DISTANCE);
    }

    @Test
    void planningJourneyDispatchesEmergencyAndPersistsCompleteModel() {
        EmergencyCall call = call("Ali");
        assertEquals(EmergencyStatus.PENDING, call.status());

        AmbulanceJourney journey = plan(call.callId(), CityArea.GULBERG, RouteAlgorithm.DIJKSTRA);

        assertEquals("J-001", journey.journeyId());
        assertEquals(call.callId(), journey.emergencyCallId());
        assertEquals(CityArea.GULBERG, journey.startingArea());
        assertEquals(CityArea.GULBERG, journey.currentArea());
        assertEquals(hospital.hospitalId(), journey.destinationHospitalId());
        assertEquals(hospital.name(), journey.destinationHospitalName());
        assertEquals(CityArea.JOHAR_TOWN, journey.destinationArea());
        assertEquals(List.of("GULBERG", "MODEL_TOWN", "JOHAR_TOWN"), journey.currentRoute());
        assertEquals(List.of(primaryFirst.roadId(), primarySecond.roadId()), journey.currentRoadIds());
        assertEquals(RouteAlgorithm.DIJKSTRA, journey.assignedAlgorithm());
        assertEquals(RouteObjective.SHORTEST_DISTANCE, journey.objective());
        assertEquals(JourneyStatus.PLANNED, journey.status());
        assertEquals(9.0, journey.totalDistanceKm());
        assertEquals(18, journey.totalTravelTimeMinutes());
        assertTrue(journey.estimatedArrivalTime().isAfter(journey.createdAt()));
        assertTrue(Files.exists(layout.ambulanceJourneysFile()));

        assertEquals(EmergencyStatus.DISPATCHED,
                dispatches.findById(call.callId()).orElseThrow().status());
        assertTrue(dispatches.peekNext().isEmpty());
    }

    @Test
    void journeyValidationRejectsInvalidPlanningInput() {
        EmergencyCall call = call("Sara");
        assertThrows(EntityNotFoundException.class, () -> journeys.planJourney(
                "EM-999", CityArea.GULBERG, hospital.hospitalId(),
                RouteAlgorithm.DIJKSTRA, RouteObjective.SHORTEST_DISTANCE));
        assertThrows(EntityNotFoundException.class, () -> journeys.planJourney(
                call.callId(), CityArea.GULBERG, "H-999",
                RouteAlgorithm.DIJKSTRA, RouteObjective.SHORTEST_DISTANCE));
        assertThrows(DomainRuleException.class, () -> journeys.planJourney(
                call.callId(), CityArea.JOHAR_TOWN, hospital.hospitalId(),
                RouteAlgorithm.DIJKSTRA, RouteObjective.SHORTEST_DISTANCE));
        assertThrows(DomainRuleException.class, () -> journeys.planJourney(
                call.callId(), CityArea.SHAHDARA, hospital.hospitalId(),
                RouteAlgorithm.DIJKSTRA, RouteObjective.SHORTEST_DISTANCE));

        plan(call.callId(), CityArea.GULBERG, RouteAlgorithm.DIJKSTRA);
        assertThrows(DomainRuleException.class, () -> plan(
                call.callId(), CityArea.DHA, RouteAlgorithm.ASTAR));

        EmergencyCall cancelled = call("Bilal");
        dispatches.cancel(cancelled.callId());
        assertThrows(DomainRuleException.class, () -> plan(
                cancelled.callId(), CityArea.GULBERG, RouteAlgorithm.DIJKSTRA));
    }

    @Test
    void journeyLifecycleTransitions() {
        EmergencyCall call = call("Ali");
        AmbulanceJourney journey = plan(call.callId(), CityArea.GULBERG, RouteAlgorithm.ASTAR);
        assertEquals(JourneyStatus.PLANNED, journey.status());

        AmbulanceJourney started = journeys.startJourney(journey.journeyId());
        assertEquals(JourneyStatus.IN_PROGRESS, started.status());

        AmbulanceJourney completed = journeys.completeJourney(journey.journeyId());
        assertEquals(JourneyStatus.COMPLETED, completed.status());
        assertFalse(completed.isActive());
        assertThrows(DomainRuleException.class, () -> journeys.startJourney(journey.journeyId()));
        assertThrows(DomainRuleException.class, () -> journeys.cancelJourney(journey.journeyId()));

        EmergencyCall secondCall = call("Neha");
        AmbulanceJourney second = plan(secondCall.callId(), CityArea.GULBERG, RouteAlgorithm.DIJKSTRA);
        AmbulanceJourney cancelled = journeys.cancelJourney(second.journeyId());
        assertEquals(JourneyStatus.CANCELLED, cancelled.status());
        assertTrue(journeys.activeJourneys().isEmpty());
    }

    @Test
    void closingUnusedRoadLeavesJourneysUntouched() {
        EmergencyCall call = call("Ali");
        AmbulanceJourney journey = plan(call.callId(), CityArea.GULBERG, RouteAlgorithm.DIJKSTRA);
        Road unused = roads.findAll().stream()
                .filter(road -> road.startArea() == CityArea.DHA)
                .findFirst().orElseThrow();

        ClosureOutcome outcome = journeys.closeRoad(unused.roadId(), "Maintenance");

        assertFalse(outcome.alreadyClosed());
        assertEquals(0, outcome.affectedJourneys());
        assertTrue(outcome.reroutes().isEmpty());
        assertEquals(RoadStatus.CLOSED, roads.findById(unused.roadId()).orElseThrow().status());
        AmbulanceJourney after = journeys.findById(journey.journeyId()).orElseThrow();
        assertEquals(journey.currentRoute(), after.currentRoute());
        assertEquals(JourneyStatus.PLANNED, after.status());
        assertTrue(journeys.reroutingHistory().isEmpty());
    }

    @Test
    void closingRoadOnActiveRouteTriggersAlternativeRouteAndHistory() {
        EmergencyCall call = call("Ali");
        AmbulanceJourney journey = plan(call.callId(), CityArea.GULBERG, RouteAlgorithm.DIJKSTRA);
        journeys.startJourney(journey.journeyId());

        ClosureOutcome outcome = journeys.closeRoad(primaryFirst.roadId(), "Flooding");

        assertEquals(1, outcome.affectedJourneys());
        assertEquals(1, outcome.reroutedJourneys());
        assertEquals(0, outcome.unreachableJourneys());
        RerouteOutcome reroute = outcome.reroutes().get(0);
        assertTrue(reroute.alternativeFound());
        AmbulanceJourney updated = reroute.journey();
        assertEquals(JourneyStatus.IN_PROGRESS, updated.status());
        assertEquals(List.of("GULBERG", "CANTT", "JOHAR_TOWN"), updated.currentRoute());
        assertEquals(11.0, updated.totalDistanceKm());
        assertEquals(22, updated.totalTravelTimeMinutes());
        assertFalse(updated.currentRoadIds().contains(primaryFirst.roadId()));

        ReroutingEvent event = reroute.event();
        assertEquals("RR-000001", event.eventId());
        assertEquals(journey.journeyId(), event.journeyId());
        assertEquals(journey.currentRoute(), event.previousRoute());
        assertEquals(updated.currentRoute(), event.newRoute());
        assertEquals(primaryFirst.roadId(), event.responsibleRoadId());
        assertEquals(RouteAlgorithm.DIJKSTRA, event.algorithm());
        assertTrue(event.successful());
        assertTrue(event.reason().contains("closed"));
        assertTrue(event.reason().contains("Flooding"));
        assertEquals(1, journeys.historyForJourney(journey.journeyId()).size());
        assertTrue(roads.findById(primaryFirst.roadId()).orElseThrow().status() == RoadStatus.CLOSED);
    }

    @Test
    void closingRoadWithNoAlternativeMarksJourneyUnreachable() {
        Road onlyLink = roads.add(CityArea.SHAHDARA, CityArea.JOHAR_TOWN, 8.0, 16, false, null);
        EmergencyCall call = call("Sara");
        AmbulanceJourney journey = plan(call.callId(), CityArea.SHAHDARA, RouteAlgorithm.ASTAR);

        ClosureOutcome outcome = journeys.closeRoad(onlyLink.roadId(), "Bridge collapse");

        assertEquals(1, outcome.affectedJourneys());
        assertEquals(0, outcome.reroutedJourneys());
        assertEquals(1, outcome.unreachableJourneys());
        RerouteOutcome reroute = outcome.reroutes().get(0);
        assertFalse(reroute.alternativeFound());
        AmbulanceJourney updated = reroute.journey();
        assertEquals(JourneyStatus.REROUTING, updated.status());
        assertTrue(updated.unreachable());
        assertTrue(updated.currentRoute().isEmpty());
        assertTrue(updated.currentRoadIds().isEmpty());
        assertEquals(0.0, updated.totalDistanceKm());
        assertEquals(0, updated.totalTravelTimeMinutes());

        ReroutingEvent event = reroute.event();
        assertFalse(event.successful());
        assertTrue(event.newRoute().isEmpty());
        assertEquals(journey.currentRoute(), event.previousRoute());
        assertTrue(event.reason().contains("no alternative route"));
        assertTrue(event.reason().contains("unreachable"));
        assertEquals(1, journeys.currentlyAffectedJourneys().size());
        assertThrows(DomainRuleException.class, () -> journeys.startJourney(journey.journeyId()));
    }

    @Test
    void multipleAffectedJourneysAreAllReroutedWithTheirOwnAlgorithms() {
        EmergencyCall first = call("Ali");
        EmergencyCall second = call("Sara");
        EmergencyCall third = call("Bilal");
        AmbulanceJourney journeyOne = plan(first.callId(), CityArea.GULBERG, RouteAlgorithm.DIJKSTRA);
        AmbulanceJourney journeyTwo = plan(second.callId(), CityArea.GULBERG, RouteAlgorithm.ASTAR);
        Road other = roads.add(CityArea.SHAHDARA, CityArea.JOHAR_TOWN, 8.0, 16, false, null);
        AmbulanceJourney unaffected = plan(third.callId(), CityArea.SHAHDARA, RouteAlgorithm.DIJKSTRA);
        assertEquals(3, journeys.activeJourneys().size());

        ClosureOutcome outcome = journeys.closeRoad(primaryFirst.roadId(), "Accident");

        assertEquals(2, outcome.affectedJourneys());
        assertEquals(2, outcome.reroutedJourneys());
        for (RerouteOutcome reroute : outcome.reroutes()) {
            assertTrue(reroute.alternativeFound());
            assertEquals(List.of("GULBERG", "CANTT", "JOHAR_TOWN"),
                    reroute.journey().currentRoute());
        }
        assertEquals(RouteAlgorithm.DIJKSTRA, outcome.reroutes().get(0).event().algorithm());
        assertEquals(RouteAlgorithm.ASTAR, outcome.reroutes().get(1).event().algorithm());
        assertEquals(2, journeys.reroutingHistory().size());

        AmbulanceJourney untouched = journeys.findById(unaffected.journeyId()).orElseThrow();
        assertEquals(List.of("SHAHDARA", "JOHAR_TOWN"), untouched.currentRoute());
        assertTrue(untouched.currentRoadIds().contains(other.roadId()));
        assertNotEqualsJourney(journeyOne, journeys.findById(journeyOne.journeyId()).orElseThrow());
        assertEquals(RouteAlgorithm.ASTAR,
                journeys.findById(journeyTwo.journeyId()).orElseThrow().assignedAlgorithm());
    }

    private static void assertNotEqualsJourney(AmbulanceJourney before, AmbulanceJourney after) {
        assertFalse(before.currentRoute().equals(after.currentRoute()));
    }

    private static byte[] readBytesOrEmpty(Path file) {
        try {
            return Files.exists(file) ? Files.readAllBytes(file) : new byte[0];
        } catch (java.io.IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    @Test
    void reopeningRestoresUnreachableJourneysAndRecordsRecoveryEvent() {
        Road onlyLink = roads.add(CityArea.SHAHDARA, CityArea.JOHAR_TOWN, 8.0, 16, false, null);
        EmergencyCall call = call("Sara");
        AmbulanceJourney journey = plan(call.callId(), CityArea.SHAHDARA, RouteAlgorithm.DIJKSTRA);
        journeys.closeRoad(onlyLink.roadId(), "Bridge collapse");
        assertTrue(journeys.findById(journey.journeyId()).orElseThrow().unreachable());

        ReopenOutcome outcome = journeys.reopenRoad(onlyLink.roadId(), "Repaired");

        assertFalse(outcome.alreadyOpen());
        assertEquals(RoadStatus.OPEN, roads.findById(onlyLink.roadId()).orElseThrow().status());
        assertEquals(1, outcome.restored().size());
        assertTrue(outcome.stillUnreachable().isEmpty());
        AmbulanceJourney restored = outcome.restored().get(0).journey();
        assertEquals(JourneyStatus.IN_PROGRESS, restored.status());
        assertEquals(List.of("SHAHDARA", "JOHAR_TOWN"), restored.currentRoute());
        assertEquals(8.0, restored.totalDistanceKm());
        ReroutingEvent event = outcome.restored().get(0).event();
        assertTrue(event.successful());
        assertEquals(onlyLink.roadId(), event.responsibleRoadId());
        assertTrue(event.previousRoute().isEmpty());
        assertEquals(restored.currentRoute(), event.newRoute());
        assertEquals(2, journeys.reroutingHistory().size());

        ReopenOutcome again = journeys.reopenRoad(onlyLink.roadId(), "");
        assertTrue(again.alreadyOpen());
    }

    @Test
    void reopeningRoadThatAlreadyHasAlternativeRouteKeepsActiveRoute() {
        EmergencyCall call = call("Ali");
        AmbulanceJourney journey = plan(call.callId(), CityArea.GULBERG, RouteAlgorithm.DIJKSTRA);
        journeys.closeRoad(primaryFirst.roadId(), "Flooding");
        AmbulanceJourney rerouted = journeys.findById(journey.journeyId()).orElseThrow();
        assertEquals(List.of("GULBERG", "CANTT", "JOHAR_TOWN"), rerouted.currentRoute());

        ReopenOutcome outcome = journeys.reopenRoad(primaryFirst.roadId(), "Cleared");

        assertTrue(outcome.restored().isEmpty());
        assertEquals(rerouted.currentRoute(),
                journeys.findById(journey.journeyId()).orElseThrow().currentRoute());
        assertEquals(1, journeys.reroutingHistory().size());
    }

    @Test
    void reroutingHistorySupportsPaginationDataAndFilters() {
        EmergencyCall first = call("Ali");
        EmergencyCall second = call("Sara");
        AmbulanceJourney one = plan(first.callId(), CityArea.GULBERG, RouteAlgorithm.DIJKSTRA);
        plan(second.callId(), CityArea.GULBERG, RouteAlgorithm.ASTAR);
        journeys.closeRoad(primaryFirst.roadId(), "Accident");
        journeys.reopenRoad(primaryFirst.roadId(), "");
        EmergencyCall third = call("Bilal");
        Road onlyLink = roads.add(CityArea.SHAHDARA, CityArea.JOHAR_TOWN, 8.0, 16, false, null);
        AmbulanceJourney stranded = plan(third.callId(), CityArea.SHAHDARA, RouteAlgorithm.ASTAR);
        journeys.closeRoad(onlyLink.roadId(), "Collapse");

        assertEquals(3, journeys.reroutingHistory().size());
        assertEquals(1, journeys.reroutingHistory(
                new ReroutingFilter(one.journeyId(), null, null, null)).size());
        assertEquals(2, journeys.reroutingHistory(
                new ReroutingFilter(null, true, null, null)).size());
        assertEquals(1, journeys.reroutingHistory(
                new ReroutingFilter(null, false, null, null)).size());
        assertEquals(2, journeys.reroutingHistory(
                new ReroutingFilter(null, null, RouteAlgorithm.ASTAR, null)).size());
        assertEquals(1, journeys.reroutingHistory(
                new ReroutingFilter(null, null, null, onlyLink.roadId())).size());
        assertEquals(1, journeys.reroutingHistory(
                new ReroutingFilter(stranded.journeyId(), false, RouteAlgorithm.ASTAR,
                        onlyLink.roadId())).size());
        assertTrue(new ReroutingFilter(null, null, null, null).description().contains("All journeys"));
        assertTrue(new ReroutingFilter(one.journeyId(), true, RouteAlgorithm.DIJKSTRA, primaryFirst.roadId())
                .description().contains("Route found"));
    }

    @Test
    void restartRecoversJourneysHistoryAndReconcilesInvalidRoutes() {
        EmergencyCall call = call("Ali");
        AmbulanceJourney journey = plan(call.callId(), CityArea.GULBERG, RouteAlgorithm.DIJKSTRA);
        journeys.closeRoad(primaryFirst.roadId(), "Flooding");
        AmbulanceJourney rerouted = journeys.findById(journey.journeyId()).orElseThrow();
        assertEquals(List.of("GULBERG", "CANTT", "JOHAR_TOWN"), rerouted.currentRoute());

        AmbulanceJourneyService restarted = new AmbulanceJourneyService(
                roads, routes, dispatches, hospitals, journeyRepo, reroutingRepo);
        assertEquals(1, restarted.activeJourneys().size());
        AmbulanceJourney restored = restarted.findById(journey.journeyId()).orElseThrow();
        assertEquals(rerouted.currentRoute(), restored.currentRoute());
        assertEquals(rerouted.currentRoadIds(), restored.currentRoadIds());
        assertEquals(JourneyStatus.PLANNED, restored.status());
        assertEquals(1, restarted.reroutingHistory().size());
        assertEquals(rerouted, journeyRepo.findById(journey.journeyId()).orElseThrow());

        // Drift scenario: a road is closed directly via RoadService, bypassing the journey service.
        Road driftRoad = roads.add(CityArea.DHA, CityArea.JOHAR_TOWN, 4.0, 8, false, null);
        EmergencyCall secondCall = call("Sara");
        AmbulanceJourney second = plan(secondCall.callId(), CityArea.DHA, RouteAlgorithm.DIJKSTRA);
        assertTrue(second.currentRoadIds().contains(driftRoad.roadId()));
        roads.close(driftRoad.roadId(), "Direct edit");
        AmbulanceJourneyService recovered = new AmbulanceJourneyService(
                roads, routes, dispatches, hospitals, journeyRepo, reroutingRepo);
        AmbulanceJourney fixed = recovered.findById(second.journeyId()).orElseThrow();
        assertTrue(fixed.currentRoute().contains("CANTT"));
        assertEquals("JOHAR_TOWN", fixed.currentRoute().get(fixed.currentRoute().size() - 1));
        assertFalse(fixed.currentRoadIds().contains(driftRoad.roadId()));
        assertTrue(recovered.historyForJourney(second.journeyId()).stream()
                .anyMatch(event -> event.successful()
                        && event.reason().contains("Stored route invalid at startup")));
    }

    @Test
    void simulationComputesAlternativeWithoutAnyPermanentChange() throws Exception {
        EmergencyCall call = call("Ali");
        AmbulanceJourney journey = plan(call.callId(), CityArea.GULBERG, RouteAlgorithm.DIJKSTRA);
        byte[] roadsBefore = readBytesOrEmpty(layout.roadsFile());
        byte[] journeysBefore = readBytesOrEmpty(layout.ambulanceJourneysFile());
        byte[] reroutingBefore = readBytesOrEmpty(layout.reroutingHistoryFile());
        byte[] roadHistoryBefore = readBytesOrEmpty(layout.roadHistoryFile());
        boolean reroutingExisted = Files.exists(layout.reroutingHistoryFile());
        int routeHistoryBefore = routes.history().size();

        SimulationResult result = journeys.simulateClosure(
                journey.journeyId(), primaryFirst.roadId(), "Simulated flooding");

        assertTrue(result.alternativeFound());
        assertEquals(List.of("GULBERG", "GULBERG"),
                List.of(result.journey().currentArea().name(),
                        result.journey().startingArea().name()));
        assertEquals(journey.currentRoute(), result.previousRoute());
        assertEquals(List.of("GULBERG", "CANTT", "JOHAR_TOWN"), result.simulatedResult().path());
        assertEquals(11.0, result.simulatedResult().totalDistanceKm());
        assertEquals(22, result.simulatedResult().totalTravelTimeMinutes());
        assertEquals("Simulated flooding", result.reason());

        assertArrayEquals(roadsBefore, readBytesOrEmpty(layout.roadsFile()));
        assertArrayEquals(journeysBefore, readBytesOrEmpty(layout.ambulanceJourneysFile()));
        assertArrayEquals(reroutingBefore, readBytesOrEmpty(layout.reroutingHistoryFile()));
        assertArrayEquals(roadHistoryBefore, readBytesOrEmpty(layout.roadHistoryFile()));
        assertEquals(reroutingExisted, Files.exists(layout.reroutingHistoryFile()));
        assertEquals(routeHistoryBefore, routes.history().size());
        assertEquals(JourneyStatus.PLANNED,
                journeys.findById(journey.journeyId()).orElseThrow().status());
        assertEquals(journey.currentRoute(),
                journeys.findById(journey.journeyId()).orElseThrow().currentRoute());
        assertEquals(RoadStatus.OPEN, roads.findById(primaryFirst.roadId()).orElseThrow().status());
        assertTrue(journeys.reroutingHistory().isEmpty());
        assertTrue(roads.graph().searchEdge(primaryFirst.roadId()).orElseThrow().isActive());
    }

    @Test
    void simulationReportsUnreachableWithoutPersistingAndRejectsInvalidTargets() {
        Road onlyLink = roads.add(CityArea.SHAHDARA, CityArea.JOHAR_TOWN, 8.0, 16, false, null);
        EmergencyCall call = call("Sara");
        AmbulanceJourney journey = plan(call.callId(), CityArea.SHAHDARA, RouteAlgorithm.ASTAR);

        SimulationResult result = journeys.simulateClosure(
                journey.journeyId(), onlyLink.roadId(), "");
        assertFalse(result.alternativeFound());
        assertFalse(result.simulatedResult().found());
        assertTrue(journeys.reroutingHistory().isEmpty());
        assertEquals(RoadStatus.OPEN, roads.findById(onlyLink.roadId()).orElseThrow().status());

        assertThrows(IllegalArgumentException.class, () -> journeys.simulateClosure(
                journey.journeyId(), primaryFirst.roadId(), ""));
        assertThrows(EntityNotFoundException.class, () -> journeys.simulateClosure(
                "J-999", onlyLink.roadId(), ""));

        EmergencyCall other = call("Bilal");
        AmbulanceJourney otherJourney = plan(other.callId(), CityArea.GULBERG, RouteAlgorithm.DIJKSTRA);
        journeys.completeJourney(otherJourney.journeyId());
        assertThrows(DomainRuleException.class, () -> journeys.simulateClosure(
                otherJourney.journeyId(), primaryFirst.roadId(), ""));

        RoadsGraphSnapshot before = new RoadsGraphSnapshot(roads.graph().edgeCount(),
                roads.graph().activeRoadCount());
        assertEquals(6, before.edges());
        assertEquals(6, before.active());
    }

    private record RoadsGraphSnapshot(int edges, long active) {
    }

    @Test
    void roadUpdateStatusTransitionsTriggerAndRestoreRerouting() {
        EmergencyCall call = call("Ali");
        AmbulanceJourney journey = plan(call.callId(), CityArea.GULBERG, RouteAlgorithm.DIJKSTRA);
        assertEquals(JourneyStatus.PLANNED, journey.status());

        RoadUpdateOutcome closed = journeys.updateRoad(
                primaryFirst.roadId(), 5.5, 11, RoadStatus.CLOSED, 1.2, "Repair");
        assertEquals(RoadStatus.CLOSED, closed.road().status());
        assertEquals(5.5, closed.road().distanceKm());
        assertEquals(1, closed.reroutes().size());
        assertTrue(closed.reroutes().get(0).alternativeFound());
        AmbulanceJourney rerouted = journeys.findById(journey.journeyId()).orElseThrow();
        assertEquals(List.of("GULBERG", "CANTT", "JOHAR_TOWN"), rerouted.currentRoute());
        assertTrue(journeys.reroutingHistory().get(0).reason().contains("status changed to CLOSED"));

        // Closing an unrelated road with no alternative leaves a journey stranded.
        Road onlyLink = roads.add(CityArea.SHAHDARA, CityArea.JOHAR_TOWN, 8.0, 16, false, null);
        EmergencyCall secondCall = call("Sara");
        AmbulanceJourney second = plan(secondCall.callId(), CityArea.SHAHDARA, RouteAlgorithm.ASTAR);
        journeys.closeRoad(onlyLink.roadId(), "Collapse");
        assertTrue(journeys.findById(second.journeyId()).orElseThrow().unreachable());

        RoadUpdateOutcome opened = journeys.updateRoad(
                onlyLink.roadId(), 8.5, 17, RoadStatus.OPEN, null, "Fixed");
        assertEquals(RoadStatus.OPEN, opened.road().status());
        assertEquals(1, opened.restored().size());
        assertTrue(opened.stillUnreachable().isEmpty());
        AmbulanceJourney restored = journeys.findById(second.journeyId()).orElseThrow();
        assertEquals(JourneyStatus.IN_PROGRESS, restored.status());
        assertEquals(List.of("SHAHDARA", "JOHAR_TOWN"), restored.currentRoute());
    }

    @Test
    void graphCopyIsIndependentForSimulation() {
        CityRoadGraph original = roads.graph();
        CityRoadGraph copy = original.copy();
        CityRoadGraph.RoadEdge edge = copy.searchEdge(primaryFirst.roadId()).orElseThrow();
        copy.replaceEdge(edge.withStatus(RoadStatus.CLOSED));

        assertTrue(original.searchEdge(primaryFirst.roadId()).orElseThrow().isActive());
        assertFalse(copy.searchEdge(primaryFirst.roadId()).orElseThrow().isActive());
        assertTrue(copy.validate().valid());
        assertTrue(original.validate().valid());
    }
}
