package com.galileobank.payments.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;

/** Cuerpo de {@code POST /api/v1/pagos/programados/{id}/pagar}: de qué cuenta sale el dinero. */
@Schema(description = "Cuenta con la que se paga.")
public record PagarPagoRequest(
        @Schema(description = "Id de la cuenta de depósito de origen (el `id` de /cuentas)",
                example = "0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b")
        @NotBlank @Pattern(regexp = "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}",
                message = "no es un id de cuenta válido") String origenId) {

    UUID accountId() {
        return UUID.fromString(origenId);
    }
}
