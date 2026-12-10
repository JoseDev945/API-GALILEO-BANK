package com.galileobank.transfers.infrastructure;

import com.galileobank.shared.domain.Money;
import com.galileobank.transfers.application.TransferLimits;
import java.math.BigDecimal;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Propiedades {@code galileo.transfers.limits.*}: topes de lo que se puede enviar fuera de las cuentas propias.
 * Se ajustan por ambiente sin recompilar (p. ej. {@code GALILEO_TRANSFERS_LIMITS_PERDAY=2000}). Los valores por
 * defecto son conservadores a propósito: es más fácil subirlos que explicar por qué se vació una cuenta.
 */
@ConfigurationProperties("galileo.transfers.limits")
record TransferLimitsProperties(
        @DefaultValue("5000.00") BigDecimal perTransfer,
        @DefaultValue("10000.00") BigDecimal perDay,
        @DefaultValue("America/Panama") ZoneId zone) {

    TransferLimits toLimits() {
        return new TransferLimits(Money.of(perTransfer), Money.of(perDay), zone);
    }
}
