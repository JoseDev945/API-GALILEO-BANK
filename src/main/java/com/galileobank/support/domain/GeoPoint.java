package com.galileobank.support.domain;

/**
 * Coordenada geográfica en grados. Valida su rango al crearse, así ninguna capa trabaja con
 * latitudes o longitudes imposibles.
 */
public record GeoPoint(double lat, double lng) {

    private static final double EARTH_RADIUS_KM = 6371.0088;

    public GeoPoint {
        if (lat < -90 || lat > 90 || lng < -180 || lng > 180 || Double.isNaN(lat) || Double.isNaN(lng)) {
            throw new IllegalArgumentException("Coordenada fuera de rango");
        }
    }

    /**
     * Distancia en línea recta sobre la superficie terrestre (fórmula de haversine). Es una
     * aproximación suficiente para ordenar "qué cajero me queda más cerca"; no es la ruta a pie.
     */
    public double distanceKmTo(GeoPoint other) {
        double dLat = Math.toRadians(other.lat - lat);
        double dLng = Math.toRadians(other.lng - lng);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat)) * Math.cos(Math.toRadians(other.lat))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.min(1, Math.sqrt(a)));
    }
}
