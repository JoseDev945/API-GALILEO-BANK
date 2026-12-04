package com.galileobank.support.application;

import com.galileobank.support.domain.GeoPoint;
import com.galileobank.support.domain.Place;
import com.galileobank.support.domain.PlaceType;
import java.util.Comparator;
import java.util.List;

/**
 * Caso de uso: sucursales y cajeros, opcionalmente filtrados por tipo y ordenados por cercanía.
 * La distancia la calcula el servidor para que todas las apps muestren lo mismo.
 */
public class FindPlacesUseCase {

    private final PlaceCatalog catalog;

    public FindPlacesUseCase(PlaceCatalog catalog) {
        this.catalog = catalog;
    }

    /**
     * @param origin dónde está el cliente; si es {@code null} no se calcula distancia y se ordena por nombre
     * @param type   si no es {@code null}, solo ese tipo de punto
     */
    public List<PlaceWithDistance> execute(GeoPoint origin, PlaceType type) {
        List<PlaceWithDistance> found = catalog.all().stream()
                .filter(place -> type == null || place.type() == type)
                .map(place -> new PlaceWithDistance(place, origin == null ? null : origin.distanceKmTo(place.location())))
                .toList();

        Comparator<PlaceWithDistance> order = origin == null
                ? Comparator.comparing((PlaceWithDistance p) -> p.place().name())
                : Comparator.comparing(PlaceWithDistance::distanceKm);
        return found.stream().sorted(order).toList();
    }
}
