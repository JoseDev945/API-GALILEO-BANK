package com.galileobank.notifications.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class GroupLabelTest {

    // Domingo 6 de diciembre de 2026, 10:42 hora de Panamá (UTC-5).
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-06T15:42:10Z"), ZoneOffset.UTC);

    private static String label(String instant) {
        return GroupLabel.of(Instant.parse(instant), CLOCK);
    }

    @Test
    void hoyYAyer() {
        assertThat(label("2026-12-06T15:00:00Z")).isEqualTo("Hoy");
        assertThat(label("2026-12-05T20:00:00Z")).isEqualTo("Ayer");
    }

    @Test
    void entreDosYSeisDiasAtrasSeUsaElNombreDelDiaConMayuscula() {
        assertThat(label("2026-12-04T15:00:00Z")).isEqualTo("Viernes"); // 2 días
        assertThat(label("2026-12-01T15:00:00Z")).isEqualTo("Martes"); // 5 días
        assertThat(label("2026-11-30T15:00:00Z")).isEqualTo("Lunes"); // 6 días
    }

    @Test
    void conUnaSemanaOMasSeUsaLaFecha() {
        assertThat(label("2026-11-29T15:00:00Z")).isEqualTo("29 de noviembre"); // 7 días
        assertThat(label("2026-03-15T15:00:00Z")).isEqualTo("15 de marzo");
        assertThat(label("2025-12-01T15:00:00Z")).isEqualTo("1 de diciembre de 2025");
    }

    @Test
    void elDiaSeCuentaEnHoraDePanamaNoEnUtc() {
        assertThat(label("2026-12-06T02:00:00Z")).isEqualTo("Ayer"); // 9 p. m. del 5 en Panamá
        assertThat(label("2026-12-07T04:00:00Z")).isEqualTo("Hoy"); // 11 p. m. del 6 en Panamá
    }

    @Test
    void laHoraEsDePanamaSinCeroALaIzquierda() {
        assertThat(GroupLabel.time(Instant.parse("2026-12-06T15:42:10Z"))).isEqualTo("10:42");
        assertThat(GroupLabel.time(Instant.parse("2026-12-06T13:00:00Z"))).isEqualTo("8:00");
        assertThat(GroupLabel.time(Instant.parse("2026-12-06T22:15:00Z"))).isEqualTo("17:15");
        assertThat(GroupLabel.time(Instant.parse("2026-12-06T05:05:00Z"))).isEqualTo("0:05");
    }
}
