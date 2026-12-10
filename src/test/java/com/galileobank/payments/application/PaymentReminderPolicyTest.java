package com.galileobank.payments.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class PaymentReminderPolicyTest {

    private static final ZoneId PANAMA = ZoneId.of("America/Panama");

    @Test
    void aceptaDeCeroATreintaDiasDeAnticipacion() {
        assertThat(new PaymentReminderPolicy(0, PANAMA).daysBefore()).isZero();
        assertThat(new PaymentReminderPolicy(30, PANAMA).daysBefore()).isEqualTo(30);
    }

    @Test
    void rechazaValoresFueraDeRangoOSinZona() {
        assertThatThrownBy(() -> new PaymentReminderPolicy(-1, PANAMA)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PaymentReminderPolicy(31, PANAMA)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PaymentReminderPolicy(3, null)).isInstanceOf(NullPointerException.class);
    }
}
