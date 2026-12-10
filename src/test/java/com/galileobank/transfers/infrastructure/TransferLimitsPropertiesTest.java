package com.galileobank.transfers.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.galileobank.shared.domain.Money;
import java.math.BigDecimal;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

class TransferLimitsPropertiesTest {

    private static TransferLimitsProperties bind(java.util.Map<String, String> values) {
        return new Binder(new MapConfigurationPropertySource(values))
                .bindOrCreate("galileo.transfers.limits", TransferLimitsProperties.class);
    }

    @Test
    void sinConfigurarUsaLosValoresConservadoresYLaZonaDePanama() {
        var limits = bind(java.util.Map.of()).toLimits();

        assertThat(limits.perTransfer()).isEqualTo(Money.of("5000.00"));
        assertThat(limits.perDay()).isEqualTo(Money.of("10000.00"));
        assertThat(limits.zone()).isEqualTo(ZoneId.of("America/Panama"));
    }

    @Test
    void sePuedenAjustarPorAmbienteSinRecompilar() {
        var limits = bind(java.util.Map.of(
                "galileo.transfers.limits.per-transfer", "250.50",
                "galileo.transfers.limits.per-day", "1000",
                "galileo.transfers.limits.zone", "UTC")).toLimits();

        assertThat(limits.perTransfer()).isEqualTo(Money.of(new BigDecimal("250.50")));
        assertThat(limits.perDay()).isEqualTo(Money.of("1000"));
        assertThat(limits.zone()).isEqualTo(ZoneId.of("UTC"));
    }
}
