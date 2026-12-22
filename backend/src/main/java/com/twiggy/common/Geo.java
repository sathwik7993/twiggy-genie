package com.twiggy.common;

public final class Geo {

    // average two-wheeler speed in city traffic, plus a fixed pickup/handover buffer
    public static final double RIDER_SPEED_KMPH = 20.0;
    public static final int PICKUP_BUFFER_MINUTES = 5;

    private static final double EARTH_RADIUS_KM = 6371.0;

    private Geo() {}

    // great-circle distance (haversine formula)
    public static double distanceKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(a));
    }

    public static int travelMinutes(double distanceKm) {
        return (int) Math.ceil(distanceKm / RIDER_SPEED_KMPH * 60) + PICKUP_BUFFER_MINUTES;
    }

    // ETA = prep time + travel time
    public static int etaMinutes(int prepMinutes, double distanceKm) {
        return prepMinutes + travelMinutes(distanceKm);
    }
}
