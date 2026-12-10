package com.galileobank.transfers.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.galileobank.shared.domain.Money;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class TransferLimitsTest {

    private static final ZoneId PANAMA = ZoneId.of("America/Panama");

    @Test
    void guardaLosLimitesYLaZonaDelBanco() {
        TransferLimits limits = new TransferLimits(Money.of("5000"), Money.of("10000"), PANAMA);

        assertThat(limits.perTransfer()).isEqualTo(Money.of("5000"));
        assertThat(limits.perDay()).isEqualTo(Money.of("10000"));
        assertThat(limits.zone()).isEqualTo(PANAMA);
    }

    @Test
    void rechazaLimitesInvalidos() {
        assertThatThrownBy(() -> new TransferLimits(Money.ZERO, Money.of("10"), PANAMA))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TransferLimits(Money.of("10"), Money.of("-1"), PANAMA))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TransferLimits(null, Money.of("10"), PANAMA))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TransferLimits(Money.of("11"), Money.of("10"), PANAMA)) // por operación > diario
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("diario");
        assertThatThrownBy(() -> new TransferLimits(Money.of("1"), Money.of("10"), null))
                .isInstanceOf(NullPointerException.class);
    }
}
