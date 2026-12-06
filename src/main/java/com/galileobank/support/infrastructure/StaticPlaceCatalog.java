package com.galileobank.support.infrastructure;

import static com.galileobank.support.domain.PlaceType.ATM;
import static com.galileobank.support.domain.PlaceType.SUCURSAL;

import com.galileobank.support.application.PlaceCatalog;
import com.galileobank.support.domain.GeoPoint;
import com.galileobank.support.domain.Place;
import java.util.List;

/**
 * Sucursales y cajeros fijos en el código, <b>datos de ejemplo</b> tomados del prototipo.
 * Cuando exista la tabla de puntos de atención, se reemplaza por un adaptador de base de datos.
 */
class StaticPlaceCatalog implements PlaceCatalog {

    private static final List<Place> PLACES = List.of(
            new Place("l1", ATM, "ATM Calle 50", "Calle 50, frente a Torre Sol", "24 horas", null, true,
                    new GeoPoint(8.9824, -79.5199)),
            new Place("l2", SUCURSAL, "Sucursal Obarrio", "Av. Samuel Lewis, Edificio Plaza Obarrio",
                    "Lun–Vie 8:00–17:00 · Sáb 9:00–13:00", "+507 300-0001", true, new GeoPoint(8.9889, -79.5206)),
            new Place("l3", ATM, "ATM Multiplaza", "Centro comercial Multiplaza, nivel 1",
                    "Horario del centro comercial", null, true, new GeoPoint(8.9776, -79.5114)),
            new Place("l4", SUCURSAL, "Sucursal Casco Antiguo", "Av. Central, Casco Viejo", "Lun–Vie 8:00–15:00",
                    "+507 300-0002", false, new GeoPoint(8.9526, -79.5359)),
            new Place("l5", ATM, "ATM Aeropuerto Albrook", "Terminal Nacional de Albrook", "24 horas", null, true,
                    new GeoPoint(8.9729, -79.5557)));

    @Override
    public List<Place> all() {
        return PLACES;
    }
}
