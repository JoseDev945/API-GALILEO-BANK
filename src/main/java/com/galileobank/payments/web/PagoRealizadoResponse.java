package com.galileobank.payments.web;

import com.galileobank.payments.domain.PaymentReceipt;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;

/** Comprobante de un pago cobrado. */
@Schema(description = "Comprobante de un pago de servicio ya cobrado.")
public record PagoRealizadoResponse(
        @Schema(description = "Id que tenía el pago programado") String id,
        @Schema(example = "Electricidad") String titulo,
        @Schema(description = "Contrato, NIS o teléfono ante el proveedor", example = "NIS-0045123") String referencia,
        @Schema(example = "38.75") BigDecimal monto,
        @Schema(description = "Cuenta de la que salió el dinero") String origenId,
        @Schema(description = "Instante del cobro, en UTC (ISO-8601)", example = "2026-12-06T15:42:10Z") Instant fecha) {

    static PagoRealizadoResponse from(PaymentReceipt receipt) {
        return new PagoRealizadoResponse(receipt.paymentId().toString(), receipt.title(), receipt.reference(),
                receipt.amount().amount(), receipt.fromAccountId().toString(), receipt.paidAt());
    }
}
