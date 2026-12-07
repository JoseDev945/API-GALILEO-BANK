package com.galileobank.transfers.web;

import com.galileobank.transfers.domain.Transfer;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;

/** Comprobante de la transferencia: lo mismo que el borrador del front más la {@code referencia} y la {@code fecha}. */
@Schema(description = "Comprobante de una transferencia ejecutada.")
public record TransferenciaResponse(
        @Schema(example = "terceros") String modo,
        @Schema(description = "Cuenta de origen") String origenId,
        @Schema(description = "Destino para mostrar: cuenta enmascarada («Cuenta de ahorros •••• 4821») o el texto del otro banco",
                example = "Cuenta de ahorros •••• 4821") String destino,
        @Schema(description = "Lo que recibe el destino", example = "100.00") BigDecimal monto,
        @Schema(example = "Pago de alquiler") String concepto,
        @Schema(description = "Comisión cobrada además del monto", example = "0.25") BigDecimal comision,
        @Schema(description = "Lo que salió de tu cuenta: monto más comisión", example = "100.25") BigDecimal total,
        @Schema(description = "Código del comprobante", example = "GB48210397") String referencia,
        @Schema(description = "Instante de la transferencia, en UTC (ISO-8601)", example = "2026-12-06T15:42:10Z") Instant fecha) {

    static TransferenciaResponse from(Transfer transfer) {
        return new TransferenciaResponse(
                transfer.mode().code(),
                transfer.fromAccountId().toString(),
                transfer.destination(),
                transfer.amount().amount(),
                transfer.concept(),
                transfer.fee().amount(),
                transfer.total().amount(),
                transfer.reference(),
                transfer.occurredAt());
    }
}
