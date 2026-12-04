package com.galileobank.support.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.galileobank.support.application.PlaceWithDistance;
import com.galileobank.support.domain.Place;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/** Sucursal o cajero. {@code distanciaKm} y {@code telefono} se omiten cuando no aplican. */
@Schema(description = "Sucursal o cajero automático.")
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LugarResponse(
        @Schema(example = "l2") String id,
        @Schema(description = "sucursal o atm", example = "sucursal") String tipo,
        @Schema(example = "Sucursal Obarrio") String nombre,
        String direccion,
        @Schema(description = "Distancia en km con un decimal; solo si se envió lat y lng", example = "0.8")
        BigDecimal distanciaKm,
        @Schema(description = "Si está atendiendo ahora") boolean abierto,
        String horario,
        @Schema(example = "+507 300-0001") String telefono,
        double lat,
        double lng) {

    static LugarResponse from(PlaceWithDistance item) {
        Place place = item.place();
        BigDecimal km = item.distanceKm() == null ? null
                : BigDecimal.valueOf(item.distanceKm()).setScale(1, RoundingMode.HALF_UP);
        return new LugarResponse(place.id(), place.type().name().toLowerCase(Locale.ROOT), place.name(),
                place.address(), km, place.isOpen(), place.schedule(), place.phone(),
                place.location().lat(), place.location().lng());
    }
}
