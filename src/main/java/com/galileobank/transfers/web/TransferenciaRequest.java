package com.galileobank.transfers.web;

import com.galileobank.shared.domain.Money;
import com.galileobank.transfers.application.MakeTransferCommand;
import com.galileobank.transfers.domain.TransferMode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Cuerpo de {@code POST /api/v1/transferencias}. La comisión no viaja aquí: la fija el servidor según el modo.
 */
@Schema(description = "Orden de transferencia.")
public record TransferenciaRequest(
        @Schema(description = "propias, terceros u otros", example = "terceros")
        @NotBlank @Pattern(regexp = "(?i)propias|terceros|otros", message = "debe ser propias, terceros u otros") String modo,
        @Schema(description = "Id de la cuenta de origen (el `id` de /cuentas)", example = "0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b")
        @NotBlank @Pattern(regexp = "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}", message = "no es un id de cuenta válido") String origenId,
        @Schema(description = """
                Según el modo: `propias` = id de otra cuenta tuya; `terceros` = número de cuenta de 10 dígitos de otro \
                cliente de Galileo BANK; `otros` = texto del destino en el otro banco.""", example = "4482910357")
        @NotBlank @Size(max = 60) String destino,
        @Schema(description = "Monto que recibe el destino, en USD, con hasta 2 decimales", example = "100.00")
        @NotNull @DecimalMin(value = "0.01", message = "debe ser mayor que cero")
        @Digits(integer = 10, fraction = 2, message = "admite hasta 2 decimales") BigDecimal monto,
        @Schema(description = "Opcional", example = "Pago de alquiler") @Size(max = 140) String concepto) {

    MakeTransferCommand toCommand(UUID ownerId) {
        return new MakeTransferCommand(ownerId, TransferMode.parse(modo), UUID.fromString(origenId), destino.strip(),
                Money.of(monto), concepto);
    }

    @Override
    public String toString() {
        return "TransferenciaRequest[]"; // contiene números de cuenta
    }
}
