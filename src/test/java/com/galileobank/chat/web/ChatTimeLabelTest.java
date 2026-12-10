package com.galileobank.chat.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class ChatTimeLabelTest {

    // 6 de diciembre de 2026, 10:42 en Panamá (UTC-5).
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-06T15:42:10Z"), ZoneOffset.UTC);

    @Test
    void laHoraSeMuestraEnPanamaSinCeroALaIzquierda() {
        assertThat(ChatTimeLabel.time(Instant.parse("2026-12-06T13:05:00Z"))).isEqualTo("8:05");
        assertThat(ChatTimeLabel.time(Instant.parse("2026-12-07T02:30:00Z"))).isEqualTo("21:30");
    }

    @Test
    void enLaListaHoyEsLaHoraAyerEsAyerYAntesEsDiaYMes() {
        assertThat(ChatTimeLabel.forList(Instant.parse("2026-12-06T13:05:00Z"), CLOCK)).isEqualTo("8:05");
        assertThat(ChatTimeLabel.forList(Instant.parse("2026-12-05T20:00:00Z"), CLOCK)).isEqualTo("Ayer");
        assertThat(ChatTimeLabel.forList(Instant.parse("2026-12-03T20:00:00Z"), CLOCK)).isEqualTo("3/12");
        // 02:30Z del 7 son las 21:30 del 6 en Panamá: sigue siendo «hoy» para el cliente.
        assertThat(ChatTimeLabel.forList(Instant.parse("2026-12-07T02:30:00Z"), CLOCK)).isEqualTo("21:30");
    }
}
