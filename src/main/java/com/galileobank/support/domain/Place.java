package com.galileobank.support.domain;

/**
 * Sucursal o cajero automático.
 *
 * @param phone   solo las sucursales tienen teléfono; puede ser {@code null}
 * @param isOpen  si está atendiendo ahora (el catálogo lo mantiene actualizado)
 */
public record Place(
        String id,
        PlaceType type,
        String name,
        String address,
        String schedule,
        String phone,
        boolean isOpen,
        GeoPoint location) {
}
