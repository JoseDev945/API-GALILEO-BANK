package com.galileobank.accounts.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.galileobank.accounts.domain.Account;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.Locale;

/** Producto del cliente. Nunca incluye el número completo, solo los últimos 4 dígitos. */
@Schema(description = "Cuenta de ahorros, cuenta corriente o tarjeta de crédito.")
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CuentaResponse(
        @Schema(description = "Id de la cuenta") String id,
        @Schema(description = "ahorros, corriente o tarjeta", example = "ahorros") String tipo,
        @Schema(example = "Cuenta de ahorros") String nombre,
        @Schema(description = "Últimos 4 dígitos del número", example = "4821") String ultimos4,
        @Schema(description = "Saldo (en tarjeta, el crédito disponible)", example = "3245.80") BigDecimal saldo,
        @Schema(description = "Solo en tarjetas: el monto es crédito disponible, no se suma al saldo total",
                example = "true") Boolean esDisponible) {

    static CuentaResponse from(Account account) {
        return new CuentaResponse(
                account.id().toString(),
                account.type().name().toLowerCase(Locale.ROOT),
                account.type().displayName(),
                account.last4(),
                account.balance().amount(),
                account.type().isCredit() ? Boolean.TRUE : null);
    }
}
