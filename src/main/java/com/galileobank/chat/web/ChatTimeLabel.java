package com.galileobank.chat.web;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Las horas que muestra el chat, en la zona del banco (Panamá) y no en UTC: un mensaje de las 9 p. m. no debe
 * caer en el día equivocado. {@code 8:05} dentro de un mensaje; en la lista, la hora si fue hoy, «Ayer» o {@code 3/12}.
 */
final class ChatTimeLabel {

    static final ZoneId BANK_ZONE = ZoneId.of("America/Panama");

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("H:mm");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d/M");

    private ChatTimeLabel() {
    }

    static String time(Instant at) {
        return TIME.format(at.atZone(BANK_ZONE));
    }

    static String forList(Instant at, Clock clock) {
        LocalDate day = at.atZone(BANK_ZONE).toLocalDate();
        LocalDate today = LocalDate.now(clock.withZone(BANK_ZONE));
        if (day.equals(today)) {
            return time(at);
        }
        return day.equals(today.minusDays(1)) ? "Ayer" : DAY.format(day);
    }
}
