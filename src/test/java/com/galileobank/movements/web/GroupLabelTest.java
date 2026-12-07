package com.galileobank.movements.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class GroupLabelTest {

    // 6 de diciembre de 2026, 10:42 hora de Panamá (UTC-5).
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-06T15:42:10Z"), ZoneOffset.UTC);

    private static String label(String instant) {
        return GroupLabel.of(Instant.parse(instant), CLOCK);
    }

    @Test
    void elMismoDiaEsHoyYElAnteriorEsAyer() {
        assertThat(label("2026-12-06T15:00:00Z")).isEqualTo("Hoy");
        assertThat(label("2026-12-05T20:00:00Z")).isEqualTo("Ayer");
    }

    @Test
    void elDiaSeCuentaEnHoraDePanamaNoEnUtc() {
        // 9 p. m. del 5 en Panamá ya es el 6 en UTC: sigue siendo "Ayer".
        assertThat(label("2026-12-06T02:00:00Z")).isEqualTo("Ayer");
        // 11 p. m. del 6 en Panamá es el 7 en UTC: sigue siendo "Hoy".
        assertThat(label("2026-12-07T04:00:00Z")).isEqualTo("Hoy");
        // Un segundo antes de la medianoche de Panamá (05:00 UTC) todavía es el día anterior; a las 05:00 ya empieza "Ayer".
        assertThat(label("2026-12-05T04:59:59Z")).isEqualTo("4 de diciembre");
        assertThat(label("2026-12-05T05:00:00Z")).isEqualTo("Ayer");
    }

    @Test
    void unDiaMasAntiguoUsaDiaYMesEnEspanol() {
        assertThat(label("2026-12-01T15:00:00Z")).isEqualTo("1 de diciembre");
        assertThat(label("2026-03-15T15:00:00Z")).isEqualTo("15 de marzo");
    }

    @Test
    void siEsDeOtroAnoSeAnadeElAno() {
        assertThat(label("2025-12-01T15:00:00Z")).isEqualTo("1 de diciembre de 2025");
    }
}
