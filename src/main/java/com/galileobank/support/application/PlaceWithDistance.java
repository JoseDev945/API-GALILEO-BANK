package com.galileobank.support.application;

import com.galileobank.support.domain.Place;

/** Un punto de atención con su distancia al cliente; {@code null} si no se conoce su ubicación. */
public record PlaceWithDistance(Place place, Double distanceKm) {
}
