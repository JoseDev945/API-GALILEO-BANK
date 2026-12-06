package com.galileobank.support.web;

import com.galileobank.support.application.FindPlacesUseCase;
import com.galileobank.support.application.ListFaqsUseCase;
import com.galileobank.support.domain.GeoPoint;
import com.galileobank.support.domain.PlaceType;
import com.galileobank.shared.domain.BusinessRuleException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import java.util.List;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Contenido de ayuda de la app: preguntas frecuentes y sucursales/cajeros cercanos. Solo lectura. */
@RestController
@RequestMapping("/api/v1")
@Validated
@Tag(name = "Ayuda", description = "Preguntas frecuentes y ubicaciones")
public class AyudaController {

    private static final String PROBLEM_JSON = "application/problem+json";

    private final ListFaqsUseCase listFaqs;
    private final FindPlacesUseCase findPlaces;

    public AyudaController(ListFaqsUseCase listFaqs, FindPlacesUseCase findPlaces) {
        this.listFaqs = listFaqs;
        this.findPlaces = findPlaces;
    }

    @GetMapping("/ayuda/faqs")
    @Operation(summary = "Preguntas frecuentes", description = "Todas las preguntas, agrupables por `categoria`.")
    @ApiResponse(responseCode = "200", description = "Lista de preguntas")
    public List<FaqResponse> faqs() {
        return listFaqs.execute().stream().map(FaqResponse::from).toList();
    }

    @GetMapping("/ubicaciones")
    @Operation(
            summary = "Sucursales y cajeros",
            description = """
                    Con `lat` y `lng` calcula la distancia a cada punto y ordena del más cercano al más lejano.
                    Sin ellas ordena por nombre y no devuelve distancia. `tipo` filtra por sucursal o atm.""")
    @ApiResponse(responseCode = "200", description = "Puntos de atención")
    @ApiResponse(responseCode = "400", description = "Coordenadas fuera de rango o `tipo` desconocido",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "Se envió solo una de las dos coordenadas (`UBICACION_INCOMPLETA`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public List<LugarResponse> ubicaciones(
            @Parameter(description = "Latitud del cliente", example = "8.9824")
            @RequestParam(required = false) @DecimalMin("-90") @DecimalMax("90") Double lat,
            @Parameter(description = "Longitud del cliente", example = "-79.5199")
            @RequestParam(required = false) @DecimalMin("-180") @DecimalMax("180") Double lng,
            @Parameter(description = "Filtrar por tipo de punto") @RequestParam(required = false) PlaceType tipo) {
        if ((lat == null) != (lng == null)) {
            throw new BusinessRuleException("UBICACION_INCOMPLETA", "Envía lat y lng juntas, o ninguna de las dos.");
        }
        GeoPoint origin = lat == null ? null : new GeoPoint(lat, lng);
        return findPlaces.execute(origin, tipo).stream().map(LugarResponse::from).toList();
    }
}
