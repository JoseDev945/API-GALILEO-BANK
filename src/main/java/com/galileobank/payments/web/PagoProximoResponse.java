package com.galileobank.payments.web;

import com.galileobank.payments.domain.ScheduledPayment;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;

/** Un pago programado. Los cuatro primeros campos son el contrato del front (`UpcomingPayment`); el resto son extra. */
@Schema(description = "Pago programado del cliente.")
public record PagoProximoResponse(
        @Schema(description = "Id del pago") String id,
        @Schema(description = "Nombre de la categoría", example = "Electricidad") String titulo,
        @Schema(description = "Texto de vencimiento listo para mostrar", example = "Vence el 10 de dic.") String vence,
        @Schema(example = "38.75") BigDecimal monto,
        @Schema(example = "electricidad") String categoriaId,
        @Schema(description = "Contrato, NIS o teléfono ante el proveedor", example = "NIS-0045123") String referencia,
        @Schema(description = "Día de vencimiento (ISO-8601, fecha de Panamá)", example = "2026-12-10") LocalDate fechaVencimiento) {

    static PagoProximoResponse from(ScheduledPayment payment, Clock clock) {
        return new PagoProximoResponse(
                payment.id().toString(),
                payment.title(),
                DueLabel.of(payment.dueDate(), clock),
                payment.amount().amount(),
                payment.categoryId(),
                payment.reference(),
                payment.dueDate());
    }
}
