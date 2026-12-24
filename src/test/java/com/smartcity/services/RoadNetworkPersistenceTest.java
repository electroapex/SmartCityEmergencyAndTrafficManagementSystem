package com.smartcity.services;

import com.smartcity.algorithms.CityRoadGraph;
import com.smartcity.common.exceptions.DuplicateEntityException;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.RoadEvent;
import com.smartcity.domain.enums.RoadStatus;
import com.smartcity.domain.models.Road;
import com.smartcity.domain.models.RoadHistoryEntry;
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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoadNetworkPersistenceTest {

    @TempDir
    Path tempDirectory;

    private StorageLayout layout;
    private JsonFileStore fileStore;
    private RoadRepository roadRepository;
    private AreaRepository areaRepository;
    private RoadHistoryRepository historyRepository;
    private RoadService roads;

    @BeforeEach
    void setUp() {
        layout = new StorageLayout(tempDirectory.resolve("data"));
        fileStore = new JsonFileStore(JsonMapperFactory.create());
        new StorageInitializer(layout, fileStore).initialize();
        roadRepository = new JsonRoadRepository(fileStore, layout);
        areaRepository = new JsonAreaRepository(fileStore, layout);
        historyRepository = new JsonRoadHistoryRepository(fileStore, layout);
        roads = new RoadService(roadRepository, areaRepository, historyRepository);
    }

    @Test
    void seedsTwelveUniqueAreasAndBuildsValidGraphOnStartup() {
        assertEquals(12, roads.areas().size());
        assertEquals(12, roads.areas().stream().map(area -> area.id()).distinct().count());
        assertEquals(12, roads.graph().vertexCount());
        assertTrue(roads.validateGraph().valid());
        assertTrue(Files.exists(layout.areasFile()));

        RoadService restarted = new RoadService(roadRepository, areaRepository, historyRepository);
        assertEquals(12, restarted.graph().vertexCount());
    }

    @Test
    void closureReopenUpdateAndRemovalSurviveRestart() {
        Road first = roads.addRoad(CityArea.GULBERG, CityArea.MODEL_TOWN, 5.2, 14,
                RoadStatus.OPEN, 1.2, false, "Arterial", "Main link");
        Road second = roads.addRoad(CityArea.MODEL_TOWN, CityArea.JOHAR_TOWN, 4.5, 12,
                RoadStatus.OPEN, 1.4, true, "Collector", "");

        roads.close(first.roadId(), "Flooding on Main Boulevard");
        roads.update(second.roadId(), 4.8, 15, RoadStatus.CONGESTED, 1.9, "Peak hour");
        roads.reopen(first.roadId(), "Water cleared");
        roads.remove(second.roadId());

        RoadService restarted = new RoadService(roadRepository, areaRepository, historyRepository);
        List<Road> restored = restarted.findAll();
        assertEquals(1, restored.size());
        assertEquals(RoadStatus.OPEN, restored.get(0).status());
        assertEquals(5.2, restored.get(0).distanceKm());
        assertEquals(1, restarted.summary().totalRoads());
        assertEquals(1, restarted.summary().activeRoads());
        assertEquals(0, restarted.summary().closedRoads());
        assertEquals(2, restarted.summary().totalConnections());
        assertTrue(restarted.validateGraph().valid());

        List<RoadHistoryEntry> history = restarted.historyFor(first.roadId());
        assertEquals(List.of(RoadEvent.REOPENED, RoadEvent.CLOSED, RoadEvent.CREATED),
                history.stream().map(RoadHistoryEntry::event).toList());
        assertTrue(history.stream().anyMatch(entry -> entry.note().contains("Flooding")));
        assertEquals(6, restarted.history().size());
        assertEquals(2, restarted.closureHistory().size());
        assertEquals(2, restarted.recentlyModified(3).size());
    }

    @Test
    void closedRoadsAreExcludedFromTraversalAndRestoredOnReopen() {
        Road first = roads.add(CityArea.GULBERG, CityArea.MODEL_TOWN, 5.2, 14, false, 1.2);
        roads.add(CityArea.MODEL_TOWN, CityArea.JOHAR_TOWN, 4.5, 12, true, null);

        roads.close(first.roadId());

        RoadService restarted = new RoadService(roadRepository, areaRepository, historyRepository);
        assertEquals(1, restarted.summary().closedRoads());
        assertEquals(1, restarted.summary().activeRoads());
        CityRoadGraph graph = restarted.graph();
        assertEquals(Set.of("GULBERG"), graph.bfs("GULBERG", true, true).reachable());
        assertEquals(Set.of("GULBERG", "MODEL_TOWN", "JOHAR_TOWN"),
                graph.bfs("GULBERG", true, false).reachable());
        assertTrue(restarted.adjacencyLines().stream()
                .anyMatch(line -> line.contains(first.roadId()) && line.contains("CLOSED")));

        restarted.reopen(first.roadId());
        CityRoadGraph reopened = restarted.graph();
        assertEquals(Set.of("GULBERG", "MODEL_TOWN", "JOHAR_TOWN"),
                reopened.bfs("GULBERG", true, true).reachable());
        assertTrue(reopened.validate().valid());
    }

    @Test
    void rejectsDuplicateAndInvalidRoadInformation() {
        roads.add(CityArea.GULBERG, CityArea.MODEL_TOWN, 5.2, 14, false, null);

        assertThrows(IllegalArgumentException.class, () -> roads.addRoad(
                CityArea.GULBERG, CityArea.GULBERG, 5.0, 10, RoadStatus.OPEN,
                null, false, "Local", ""));
        assertThrows(DuplicateEntityException.class, () -> roads.addRoad(
                CityArea.MODEL_TOWN, CityArea.GULBERG, 5.0, 10, RoadStatus.OPEN,
                null, true, "Local", ""));
        assertThrows(DuplicateEntityException.class, () -> roads.addRoad(
                CityArea.GULBERG, CityArea.MODEL_TOWN, 7.0, 20, RoadStatus.OPEN,
                null, true, "Local", ""));
        assertThrows(IllegalArgumentException.class, () -> roads.addRoad(
                CityArea.DHA, CityArea.CANTT, 0, 10, RoadStatus.OPEN, null, false, "Local", ""));
        assertThrows(IllegalArgumentException.class, () -> roads.addRoad(
                CityArea.DHA, CityArea.CANTT, 3.8, -5, RoadStatus.OPEN, null, false, "Local", ""));
        assertThrows(IllegalArgumentException.class, () -> roads.addRoad(
                CityArea.DHA, CityArea.CANTT, 3.8, 10, RoadStatus.OPEN, -1.0, false, "Local", ""));
        assertEquals(1, roads.findAll().size());
    }

    @Test
    void oneWayAndUndirectedConnectivityAreReportedSeparately() throws Exception {
        roads.addRoad(CityArea.GULBERG, CityArea.MODEL_TOWN, 5.2, 14,
                RoadStatus.OPEN, null, true, "Arterial", "");
        roads.addRoad(CityArea.MODEL_TOWN, CityArea.JOHAR_TOWN, 4.5, 12,
                RoadStatus.OPEN, null, false, "Collector", "");

        CityRoadGraph.ConnectivityReport report = roads.connectivity(true);
        assertFalse(report.undirectedConnected());
        assertFalse(report.directedStronglyConnected());
        assertEquals(10, report.undirectedComponents().size());
        assertEquals(11, report.directedComponents().size());

        CityRoadGraph graph = roads.graph();
        assertEquals(Set.of("JOHAR_TOWN", "MODEL_TOWN"), graph.bfs("JOHAR_TOWN", true, true).reachable());
        assertEquals(Set.of("JOHAR_TOWN", "MODEL_TOWN", "GULBERG"),
                graph.bfs("JOHAR_TOWN", false, true).reachable());
    }

    @Test
    void jsonContainsOnlyDomainRecordsAndNoGraphInternals() throws Exception {
        Road road = roads.add(CityArea.GULBERG, CityArea.CANTT, 3.8, 10, false, 1.1);
        roads.close(road.roadId(), "Resurfacing");

        String roadsJson = Files.readString(layout.roadsFile());
        String areasJson = Files.readString(layout.areasFile());
        String historyJson = Files.readString(layout.roadHistoryFile());

        assertTrue(roadsJson.contains("\"roadId\""));
        assertTrue(roadsJson.contains("\"oneWay\""));
        assertFalse(roadsJson.contains("adjacency"));
        assertTrue(areasJson.contains("\"GULBERG\""));
        assertTrue(areasJson.contains("\"ANARKALI\""));
        assertTrue(historyJson.contains("\"CLOSED\""));
        assertTrue(historyJson.contains("Resurfacing"));
    }
}
