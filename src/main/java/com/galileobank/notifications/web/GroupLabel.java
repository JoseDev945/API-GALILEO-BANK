package com.galileobank.notifications.web;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;

/**
 * Etiqueta y hora con las que la pantalla agrupa las notificaciones: "Hoy", "Ayer", el día de la semana ("Lunes")
 * hasta una semana atrás y, después, la fecha ("1 de diciembre").
 *
 * <p>El día se calcula en la zona del banco (Panamá) y no en UTC, para que un aviso de las 9 p. m. no caiga bajo
 * el día equivocado.
 */
final class GroupLabel {

    static final ZoneId BANK_ZONE = ZoneId.of("America/Panama");

    private static final Locale SPANISH = Locale.of("es");
    /** Hasta cuántos días atrás se muestra el nombre del día en vez de la fecha. */
    private static final int WEEKDAY_DAYS = 6;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("H:mm");

    private GroupLabel() {
    }

    static String of(Instant createdAt, Clock clock) {
        LocalDate day = createdAt.atZone(BANK_ZONE).toLocalDate();
        LocalDate today = LocalDate.now(clock.withZone(BANK_ZONE));
        if (day.equals(today)) {
            return "Hoy";
        }
        if (day.equals(today.minusDays(1))) {
            return "Ayer";
        }
        if (day.isAfter(today.minusDays(WEEKDAY_DAYS + 1L)) && day.isBefore(today)) {
            String name = day.getDayOfWeek().getDisplayName(TextStyle.FULL, SPANISH);
            return name.substring(0, 1).toUpperCase(SPANISH) + name.substring(1);
        }
        String label = day.getDayOfMonth() + " de " + day.getMonth().getDisplayName(TextStyle.FULL, SPANISH);
        return day.getYear() == today.getYear() ? label : label + " de " + day.getYear();
    }

    /** Hora en Panamá sin cero a la izquierda: {@code 8:00}, {@code 17:15}. */
    static String time(Instant createdAt) {
        return TIME.format(createdAt.atZone(BANK_ZONE));
    }
}
