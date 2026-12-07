package com.galileobank.payments.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class DueLabelTest {

    // 6 de diciembre de 2026, 10:42 en Panamá.
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-06T15:42:10Z"), ZoneOffset.UTC);

    @Test
    void futurosYVencidosUsanLaFechaAbreviada() {
        assertThat(DueLabel.of(LocalDate.of(2026, 12, 10), CLOCK)).isEqualTo("Vence el 10 de dic.");
        assertThat(DueLabel.of(LocalDate.of(2026, 12, 7), CLOCK)).isEqualTo("Vence el 7 de dic.");
        assertThat(DueLabel.of(LocalDate.of(2026, 12, 3), CLOCK)).isEqualTo("Venció el 3 de dic.");
    }

    @Test
    void hoyDiceVenceHoy() {
        assertThat(DueLabel.of(LocalDate.of(2026, 12, 6), CLOCK)).isEqualTo("Vence hoy");
    }

    @Test
    void hoyEsElDiaDePanamaNoElDeUtc() {
        Clock lateNight = Clock.fixed(Instant.parse("2026-12-07T03:00:00Z"), ZoneOffset.UTC); // 10 p. m. del 6 en Panamá
        assertThat(DueLabel.of(LocalDate.of(2026, 12, 6), lateNight)).isEqualTo("Vence hoy");
    }

    @Test
    void otroAnoLlevaElAno() {
        assertThat(DueLabel.of(LocalDate.of(2027, 1, 15), CLOCK)).isEqualTo("Vence el 15 de ene. de 2027");
        assertThat(DueLabel.of(LocalDate.of(2025, 9, 1), CLOCK)).isEqualTo("Venció el 1 de sep. de 2025");
    }

    @Test
    void losDoceMesesTienenAbreviatura() {
        String[] esperadas = {"ene.", "feb.", "mar.", "abr.", "may.", "jun.", "jul.", "ago.", "sep.", "oct.", "nov.", "dic."};
        for (int mes = 1; mes <= 12; mes++) {
            assertThat(DueLabel.of(LocalDate.of(2026, mes, 28), CLOCK)).endsWith("28 de " + esperadas[mes - 1]);
        }
    }
}
