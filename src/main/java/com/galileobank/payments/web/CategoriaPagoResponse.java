package com.galileobank.payments.web;

import com.galileobank.payments.domain.PaymentCategory;
import io.swagger.v3.oas.annotations.media.Schema;

/** Categoría de la cuadrícula de «Pagos». */
@Schema(description = "Categoría de servicio que se puede pagar.")
public record CategoriaPagoResponse(
        @Schema(description = "Se manda como `categoriaId` al programar un pago", example = "electricidad") String id,
        @Schema(example = "Electricidad") String nombre,
        @Schema(description = "Nombre del ícono del front", example = "bolt") String icon) {

    static CategoriaPagoResponse from(PaymentCategory category) {
        return new CategoriaPagoResponse(category.id(), category.name(), category.icon());
    }
}
