package com.galileobank.contacts.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FrequentContactTest {

    private static final UUID ANA = UUID.randomUUID();
    private static final UUID LUIS = UUID.randomUUID();
    private static final Instant T0 = Instant.parse("2026-12-06T15:00:00Z");

    @Test
    void elPrimerEnvioCreaElContactoConUnoYUnEnvioMasLoSuma() {
        FrequentContact first = FrequentContact.first(ANA, LUIS, "  Luis Pérez ", T0);

        assertThat(first.name()).isEqualTo("Luis Pérez");
        assertThat(first.sendCount()).isEqualTo(1);

        FrequentContact again = first.sentAgain("Luis A. Pérez", T0.plusSeconds(60));
        assertThat(again.sendCount()).isEqualTo(2);
        assertThat(again.name()).isEqualTo("Luis A. Pérez"); // el nombre vigente
        assertThat(again.lastSentAt()).isEqualTo(T0.plusSeconds(60));
    }

    @Test
    void unEnvioConFechaAnteriorNoHaceRetrocederLaUltimaFecha() {
        FrequentContact c = FrequentContact.first(ANA, LUIS, "Luis Pérez", T0).sentAgain("Luis Pérez", T0.minusSeconds(5));

        assertThat(c.lastSentAt()).isEqualTo(T0);
    }

    @Test
    void lasInicialesSonLaDelPrimerNombreYLaDelUltimoApellido() {
        assertThat(FrequentContact.first(ANA, LUIS, "Luis Pérez", T0).initials()).isEqualTo("LP");
        assertThat(FrequentContact.first(ANA, LUIS, "Ana De La Cruz", T0).initials()).isEqualTo("AC");
        assertThat(FrequentContact.first(ANA, LUIS, "madonna", T0).initials()).isEqualTo("M");
    }

    @Test
    void rechazaDatosInvalidos() {
        assertThatThrownBy(() -> FrequentContact.first(ANA, LUIS, "  ", T0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new FrequentContact(ANA, LUIS, "Luis", 0, T0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> FrequentContact.first(null, LUIS, "Luis", T0)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> FrequentContact.first(ANA, null, "Luis", T0)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> FrequentContact.first(ANA, LUIS, null, T0)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> FrequentContact.first(ANA, LUIS, "Luis", null)).isInstanceOf(NullPointerException.class);
    }
}
