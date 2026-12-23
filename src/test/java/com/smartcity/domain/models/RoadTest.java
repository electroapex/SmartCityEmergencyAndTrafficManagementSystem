package com.smartcity.domain.models;

import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.RoadStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoadTest {

    private static Road road() {
        return Road.bidirectional(
                "R-001", CityArea.GULBERG, CityArea.DHA, 12.5, 20, RoadStatus.OPEN, 1.2);
    }

    @Test
    void bidirectionalRoadConnectsBothDirections() {
        Road road = road();

        assertTrue(road.isBidirectional());
        assertTrue(road.connects(CityArea.GULBERG, CityArea.DHA));
        assertTrue(road.connects(CityArea.DHA, CityArea.GULBERG));
        assertFalse(road.connects(CityArea.GULBERG, CityArea.CANTT));
    }

    @Test
    void oneWayRoadConnectsOnlyForward() {
        Road road = Road.oneWay(
                "R-002", CityArea.MODEL_TOWN, CityArea.JOHAR_TOWN, 8.0, 15, RoadStatus.OPEN, null);

        assertFalse(road.isBidirectional());
        assertTrue(road.connects(CityArea.MODEL_TOWN, CityArea.JOHAR_TOWN));
        assertFalse(road.connects(CityArea.JOHAR_TOWN, CityArea.MODEL_TOWN));
    }

    @Test
    void rejectsInvalidDistance() {
        assertThrows(IllegalArgumentException.class, () -> Road.bidirectional(
                "R-001", CityArea.GULBERG, CityArea.DHA, 0, 20, RoadStatus.OPEN, null));
        assertThrows(IllegalArgumentException.class, () -> Road.bidirectional(
                "R-001", CityArea.GULBERG, CityArea.DHA, -1, 20, RoadStatus.OPEN, null));
        assertThrows(IllegalArgumentException.class, () -> Road.bidirectional(
                "R-001", CityArea.GULBERG, CityArea.DHA, Double.NaN, 20, RoadStatus.OPEN, null));
        assertThrows(IllegalArgumentException.class, () -> Road.bidirectional(
                "R-001", CityArea.GULBERG, CityArea.DHA, Double.POSITIVE_INFINITY, 20, RoadStatus.OPEN, null));
    }

    @Test
    void rejectsInvalidTravelTime() {
        assertThrows(IllegalArgumentException.class, () -> Road.bidirectional(
                "R-001", CityArea.GULBERG, CityArea.DHA, 10, 0, RoadStatus.OPEN, null));
        assertThrows(IllegalArgumentException.class, () -> Road.bidirectional(
                "R-001", CityArea.GULBERG, CityArea.DHA, 10, -1, RoadStatus.OPEN, null));
    }

    @Test
    void rejectsTheSameStartAndEndArea() {
        assertThrows(IllegalArgumentException.class, () -> Road.bidirectional(
                "R-001", CityArea.GULBERG, CityArea.GULBERG, 10, 20, RoadStatus.OPEN, null));
    }

    @Test
    void validatesOptionalTrafficWeight() {
        assertFalse(roadWithWeight(null).hasTrafficWeight());
        assertEquals(2.5, roadWithWeight(2.5).trafficWeightOr(1.0), 1.0e-9);
        assertEquals(1.0, roadWithWeight(null).trafficWeightOr(1.0), 1.0e-9);

        assertThrows(IllegalArgumentException.class, () -> roadWithWeight(0.0));
        assertThrows(IllegalArgumentException.class, () -> roadWithWeight(-1.0));
        assertThrows(IllegalArgumentException.class, () -> roadWithWeight(Double.NaN));
    }

    @Test
    void withersCreateUpdatedCopies() {
        Road original = road();

        Road closed = original.withStatus(RoadStatus.CLOSED);
        Road weighted = original.withTrafficWeight(2.0);

        assertEquals(RoadStatus.OPEN, original.status());
        assertEquals(RoadStatus.CLOSED, closed.status());
        assertEquals(2.0, weighted.trafficWeight(), 1.0e-9);
        assertEquals(1.2, original.trafficWeight(), 1.0e-9);
    }

    @Test
    void equalityIncludesAllFields() {
        assertEquals(road(), road());
        assertEquals(road().hashCode(), road().hashCode());
        assertNotEquals(road(), road().withStatus(RoadStatus.CLOSED));
    }

    private static Road roadWithWeight(Double weight) {
        return Road.bidirectional(
                "R-001", CityArea.GULBERG, CityArea.DHA, 12.5, 20, RoadStatus.OPEN, weight);
    }
}
