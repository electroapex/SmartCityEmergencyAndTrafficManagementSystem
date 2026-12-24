package com.smartcity.algorithms;

import com.smartcity.domain.enums.CityArea;

import java.util.Map;

/**
 * Approximate geographic centroids for the twelve Lahore areas, used only to
 * build a conservative A* heuristic.
 *
 * <p>These centroids are presentation-level approximations, not surveyed road
 * endpoints. {@link AStarHeuristic} calibrates them against the actual edge
 * costs in the current graph so the resulting lower bound remains admissible
 * and consistent. See {@link AStarHeuristic} for the proof and limitations.</p>
 */
public final class AreaCoordinates {

    private static final double EARTH_RADIUS_KM = 6371.0088;
    private static final Map<CityArea, GeoPoint> POINTS = Map.ofEntries(
            Map.entry(CityArea.GULBERG, new GeoPoint(31.5330, 74.3410)),
            Map.entry(CityArea.MODEL_TOWN, new GeoPoint(31.5580, 74.3380)),
            Map.entry(CityArea.DHA, new GeoPoint(31.4800, 74.3500)),
            Map.entry(CityArea.CANTT, new GeoPoint(31.5410, 74.3440)),
            Map.entry(CityArea.JOHAR_TOWN, new GeoPoint(31.4930, 74.3240)),
            Map.entry(CityArea.GARDEN_TOWN, new GeoPoint(31.5200, 74.3300)),
            Map.entry(CityArea.FAISAL_TOWN, new GeoPoint(31.5260, 74.3260)),
            Map.entry(CityArea.TOWNSHIP, new GeoPoint(31.4900, 74.3100)),
            Map.entry(CityArea.IQBAL_TOWN, new GeoPoint(31.5050, 74.3100)),
            Map.entry(CityArea.SHAHDARA, new GeoPoint(31.6050, 74.3550)),
            Map.entry(CityArea.WAPDA_TOWN, new GeoPoint(31.4750, 74.2950)),
            Map.entry(CityArea.ANARKALI, new GeoPoint(31.5630, 74.3400)));

    private AreaCoordinates() {
    }

    public record GeoPoint(double latitude, double longitude) {
    }

    /** Returns the approximate centroid of a registered area, or null when unknown. */
    public static GeoPoint pointFor(String areaId) {
        CityArea area = areaOrNull(areaId);
        return area == null ? null : POINTS.get(area);
    }

    /** Great-circle distance in kilometers between two area centroids; 0 if unknown. */
    public static double distanceKm(String fromAreaId, String toAreaId) {
        CityArea from = areaOrNull(fromAreaId);
        CityArea to = areaOrNull(toAreaId);
        if (from == null || to == null || from == to) {
            return 0;
        }
        return distanceKm(POINTS.get(from), POINTS.get(to));
    }

    /** Haversine great-circle distance in kilometers. */
    public static double distanceKm(GeoPoint first, GeoPoint second) {
        double lat1 = Math.toRadians(first.latitude());
        double lat2 = Math.toRadians(second.latitude());
        double deltaLat = Math.toRadians(second.latitude() - first.latitude());
        double deltaLon = Math.toRadians(second.longitude() - first.longitude());
        double a = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2)
                + Math.cos(lat1) * Math.cos(lat2)
                * Math.sin(deltaLon / 2) * Math.sin(deltaLon / 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.min(1.0, Math.sqrt(a)));
    }

    private static CityArea areaOrNull(String areaId) {
        if (areaId == null) {
            return null;
        }
        try {
            return CityArea.valueOf(areaId);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
