package com.galileobank.movements.web;

import com.galileobank.movements.domain.Movement;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;

/** Movimiento del estado de cuenta. Los cinco primeros campos son el contrato del front; los dos últimos son extra. */
@Schema(description = "Compra, depósito, transferencia u otro movimiento de una cuenta.")
public record MovimientoResponse(
        @Schema(description = "Id del movimiento") String id,
        @Schema(example = "Compra en supermercado") String titulo,
        @Schema(description = "Etiqueta de la categoría", example = "Débito") String categoria,
        @Schema(description = "Negativo = gasto, positivo = ingreso", example = "-54.20") BigDecimal monto,
        @Schema(description = "Etiqueta para agrupar en pantalla, en hora de Panamá: Hoy, Ayer o «1 de diciembre»",
                example = "Hoy") String grupo,
        @Schema(description = "Id de la cuenta a la que afecta (el mismo `id` de /cuentas)") String cuentaId,
        @Schema(description = "Instante exacto en UTC (ISO-8601), por si el front quiere ordenar o mostrar la hora",
                example = "2026-12-06T15:42:10Z") Instant fecha) {

    static MovimientoResponse from(Movement movement, Clock clock) {
        return new MovimientoResponse(
                movement.id().toString(),
                movement.title(),
                movement.category(),
                movement.amount().amount(),
                GroupLabel.of(movement.occurredAt(), clock),
                movement.accountId().toString(),
                movement.occurredAt());
    }
}
