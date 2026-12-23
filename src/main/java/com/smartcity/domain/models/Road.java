package com.smartcity.domain.models;

import com.smartcity.common.utilities.DomainValidation;
import com.smartcity.domain.enums.CityArea;
import com.smartcity.domain.enums.RoadStatus;

import java.util.Objects;

/**
 * A road segment between two Lahore areas.
 *
 * <p>Roads are bidirectional by default. A road marked {@code oneWay} can only
 * be traversed from {@link #startArea()} to {@link #endArea()}; a
 * bidirectional road can be traversed in either direction.</p>
 *
 * <p>Distance is expressed in kilometers, travel time in minutes, and the
 * optional traffic weight is a positive multiplier supplied by the traffic
 * layer.</p>
 */
public record Road(
        String roadId,
        CityArea startArea,
        CityArea endArea,
        double distanceKm,
        int travelTimeMinutes,
        RoadStatus status,
        Double trafficWeight,
        boolean oneWay) {

    public Road {
        roadId = DomainValidation.requireIdentifier(roadId, "roadId");
        startArea = Objects.requireNonNull(startArea, "startArea");
        endArea = Objects.requireNonNull(endArea, "endArea");
        if (startArea == endArea) {
            throw new IllegalArgumentException("startArea and endArea must be different");
        }
        distanceKm = DomainValidation.requirePositiveFinite(distanceKm, "distanceKm");
        travelTimeMinutes = DomainValidation.requirePositive(travelTimeMinutes, "travelTimeMinutes");
        status = Objects.requireNonNull(status, "status");
        if (trafficWeight != null) {
            trafficWeight = DomainValidation.requirePositiveFinite(trafficWeight, "trafficWeight");
        }
    }

    public static Road bidirectional(
            String roadId,
            CityArea startArea,
            CityArea endArea,
            double distanceKm,
            int travelTimeMinutes,
            RoadStatus status,
            Double trafficWeight) {
        return new Road(
                roadId, startArea, endArea, distanceKm, travelTimeMinutes, status, trafficWeight, false);
    }

    public static Road oneWay(
            String roadId,
            CityArea startArea,
            CityArea endArea,
            double distanceKm,
            int travelTimeMinutes,
            RoadStatus status,
            Double trafficWeight) {
        return new Road(
                roadId, startArea, endArea, distanceKm, travelTimeMinutes, status, trafficWeight, true);
    }

    public boolean isBidirectional() {
        return !oneWay;
    }

    public boolean hasTrafficWeight() {
        return trafficWeight != null;
    }

    public double trafficWeightOr(double fallback) {
        return trafficWeight == null ? fallback : trafficWeight;
    }

    /**
     * Returns whether this road can be traversed from {@code from} to
     * {@code to}, honoring the one-way flag.
     */
    public boolean connects(CityArea from, CityArea to) {
        if (from == startArea && to == endArea) {
            return true;
        }
        return !oneWay && from == endArea && to == startArea;
    }

    public Road withStatus(RoadStatus newStatus) {
        return new Road(
                roadId, startArea, endArea, distanceKm, travelTimeMinutes,
                newStatus, trafficWeight, oneWay);
    }

    public Road withTrafficWeight(Double newTrafficWeight) {
        return new Road(
                roadId, startArea, endArea, distanceKm, travelTimeMinutes,
                status, newTrafficWeight, oneWay);
    }
}
