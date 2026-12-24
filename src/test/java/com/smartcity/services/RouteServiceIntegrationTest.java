package com.smartcity.services;

import com.smartcity.algorithms.RouteAlgorithm;
import com.smartcity.algorithms.RouteObjective;
import com.smartcity.algorithms.RouteResult;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.RoadStatus;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.JsonMapperFactory;
import com.smartcity.persistence.json.StorageInitializer;
import com.smartcity.persistence.json.StorageLayout;
import com.smartcity.persistence.repositories.AreaRepository;
import com.smartcity.persistence.repositories.JsonAreaRepository;
import com.smartcity.persistence.repositories.JsonRoadHistoryRepository;
import com.smartcity.persistence.repositories.JsonRoadRepository;
import com.smartcity.persistence.repositories.RoadHistoryRepository;
import com.smartcity.persistence.repositories.RoadRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RouteServiceIntegrationTest {

    @TempDir
    Path tempDirectory;

    private StorageLayout layout;
    private RoadRepository roadRepository;
    private AreaRepository areaRepository;
    private RoadHistoryRepository historyRepository;
    private RoadService roads;
    private RouteService routeService;

    @BeforeEach
    void setUp() {
        layout = new StorageLayout(tempDirectory.resolve("data"));
        JsonFileStore store = new JsonFileStore(JsonMapperFactory.create());
        new StorageInitializer(layout, store).initialize();
        roadRepository = new JsonRoadRepository(store, layout);
        areaRepository = new JsonAreaRepository(store, layout);
        historyRepository = new JsonRoadHistoryRepository(store, layout);
        roads = new RoadService(roadRepository, areaRepository, historyRepository);
        routeService = new RouteService(roads);
    }

    @Test
    void bothAlgorithmsUseTheSameLiveGraphAndAgreeOnOptimalCost() {
        roads.add(CityArea.GULBERG, CityArea.MODEL_TOWN, 5.2, 14, false, 1.2);
        roads.add(CityArea.MODEL_TOWN, CityArea.JOHAR_TOWN, 4.5, 12, true, 1.1);
        roads.add(CityArea.GULBERG, CityArea.CANTT, 3.8, 9, false, null);
        roads.add(CityArea.CANTT, CityArea.JOHAR_TOWN, 12.0, 25, false, null);

        for (RouteObjective objective : RouteObjective.values()) {
            RouteService.RouteComparison comparison = routeService.compare(
                    "GULBERG", "JOHAR_TOWN", objective);
            assertTrue(comparison.bothFound());
            assertTrue(comparison.sameOptimalCost());
            assertEquals(comparison.dijkstra().totalCost(), comparison.aStar().totalCost(), 1e-6);
            if (objective == RouteObjective.SHORTEST_DISTANCE) {
                assertEquals(comparison.dijkstra().totalDistanceKm(),
                        comparison.aStar().totalDistanceKm(), 1e-6);
            } else {
                assertEquals(comparison.dijkstra().totalTravelTimeMinutes(),
                        comparison.aStar().totalTravelTimeMinutes());
            }
        }
        assertEquals(4, routeService.history().size());
    }

    @Test
    void closuresExcludeRoadsAndReopeningRestoresRoutesAfterRestart() {
        roads.add(CityArea.GULBERG, CityArea.DHA, 2.0, 5, false, null);
        roads.add(CityArea.GULBERG, CityArea.CANTT, 5.0, 12, false, null);
        roads.add(CityArea.CANTT, CityArea.DHA, 5.0, 12, false, null);
        RouteResult direct = routeService.find(
                RouteAlgorithm.DIJKSTRA, "GULBERG", "DHA", RouteObjective.SHORTEST_DISTANCE);
        assertEquals(List.of("GULBERG", "DHA"), direct.path());

        RoadService restartedRoads = new RoadService(
                roadRepository, areaRepository, historyRepository);
        RouteService restartedRoutes = new RouteService(restartedRoads);
        restartedRoads.close(
                restartedRoads.findAll().stream()
                        .filter(road -> road.startArea() == CityArea.GULBERG
                                && road.endArea() == CityArea.DHA)
                        .findFirst().orElseThrow().roadId(),
                "Flooding");

        RouteResult detour = restartedRoutes.find(
                RouteAlgorithm.ASTAR, "GULBERG", "DHA", RouteObjective.SHORTEST_DISTANCE);
        assertEquals(List.of("GULBERG", "CANTT", "DHA"), detour.path());
        assertEquals(10.0, detour.totalDistanceKm());
        assertTrue(restartedRoutes.compare("GULBERG", "DHA",
                RouteObjective.SHORTEST_DISTANCE).sameOptimalCost());

        restartedRoads.reopen(
                restartedRoads.findAll().stream()
                        .filter(road -> road.status() == RoadStatus.CLOSED)
                        .findFirst().orElseThrow().roadId());
        RouteResult restored = restartedRoutes.find(
                RouteAlgorithm.DIJKSTRA, "GULBERG", "DHA", RouteObjective.SHORTEST_DISTANCE);
        assertEquals(List.of("GULBERG", "DHA"), restored.path());
    }

    @Test
    void historyTracksSessionResultsAndClears() {
        roads.add(CityArea.GULBERG, CityArea.MODEL_TOWN, 5.2, 14, false, null);
        routeService.find(RouteAlgorithm.DIJKSTRA, "GULBERG", "MODEL_TOWN",
                RouteObjective.SHORTEST_DISTANCE);
        routeService.find(RouteAlgorithm.ASTAR, "GULBERG", "MODEL_TOWN",
                RouteObjective.LOWEST_TRAVEL_TIME);
        assertEquals(2, routeService.history().size());
        routeService.clearHistory();
        assertTrue(routeService.history().isEmpty());
    }
}
