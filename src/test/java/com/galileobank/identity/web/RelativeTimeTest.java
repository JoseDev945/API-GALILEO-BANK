package com.galileobank.identity.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class RelativeTimeTest {

    // 6 de diciembre de 2026, 10:42 en Panamá.
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-06T15:42:10Z"), ZoneOffset.UTC);

    private static String of(String instant) {
        return RelativeTime.of(Instant.parse(instant), CLOCK);
    }

    @Test
    void hoyYAyer() {
        assertThat(of("2026-12-06T15:00:00Z")).isEqualTo("hoy");
        assertThat(of("2026-12-05T20:00:00Z")).isEqualTo("ayer");
    }

    @Test
    void menosDeUnMesSeCuentaEnDias() {
        assertThat(of("2026-12-04T15:00:00Z")).isEqualTo("hace 2 días");
        assertThat(of("2026-11-07T15:00:00Z")).isEqualTo("hace 29 días");
    }

    @Test
    void desdeUnMesSeCuentaEnMesesConSingular() {
        assertThat(of("2026-11-06T15:00:00Z")).isEqualTo("hace 1 mes");
        assertThat(of("2026-09-06T15:00:00Z")).isEqualTo("hace 3 meses");
        assertThat(of("2025-12-07T15:00:00Z")).isEqualTo("hace 11 meses");
    }

    @Test
    void desdeUnAnoSeCuentaEnAnosConSingular() {
        assertThat(of("2025-12-06T15:00:00Z")).isEqualTo("hace 1 año");
        assertThat(of("2023-01-01T15:00:00Z")).isEqualTo("hace 3 años");
    }

    @Test
    void unaFechaFuturaOHoyEnPanamaNoSePasaDeHoy() {
        assertThat(of("2026-12-20T15:00:00Z")).isEqualTo("hoy");
        // 2026-12-07T03:00Z es el 6 de diciembre a las 10 p. m. en Panamá.
        assertThat(RelativeTime.of(Instant.parse("2026-12-07T03:00:00Z"), CLOCK)).isEqualTo("hoy");
    }
}
