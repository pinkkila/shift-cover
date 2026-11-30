package com.pinkkila.backend.scheduling;

/**
 * The estimated travel time between two visits: the straight-line distance × 1.3 for the roads, at 25 km/h in
 * city traffic, rounded up, plus a 10-minute buffer for parking and getting in. Simple and deterministic, and a
 * routing API could replace it later.
 */
public final class TravelTime {

    private static final double ROAD_FACTOR = 1.3;
    private static final double SPEED_KMH = 25.0;
    private static final int BUFFER_MINUTES = 10;

    private TravelTime() {
    }

    public static int minutes(GeoPoint from, GeoPoint to) {
        double roadKm = from.distanceKmTo(to) * ROAD_FACTOR;
        return (int) Math.ceil(roadKm / SPEED_KMH * 60) + BUFFER_MINUTES;
    }

}
