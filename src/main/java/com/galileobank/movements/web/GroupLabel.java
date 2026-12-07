package com.galileobank.movements.web;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.Locale;

/**
 * Etiqueta con la que la pantalla agrupa los movimientos: "Hoy", "Ayer" o "1 de diciembre".
 *
 * <p>El día se calcula en la zona del banco (Panamá) y no en UTC: una compra a las 9 p. m. hora de Panamá
 * ya es "mañana" en UTC y aparecería bajo el día equivocado. Si el movimiento es de otro año se añade el
 * año ("1 de diciembre de 2025") para que no se confunda con el del año en curso.
 */
final class GroupLabel {

    static final ZoneId BANK_ZONE = ZoneId.of("America/Panama");

    private static final Locale SPANISH = Locale.of("es");

    private GroupLabel() {
    }

    static String of(Instant occurredAt, Clock clock) {
        LocalDate day = occurredAt.atZone(BANK_ZONE).toLocalDate();
        LocalDate today = LocalDate.now(clock.withZone(BANK_ZONE));
        if (day.equals(today)) {
            return "Hoy";
        }
        if (day.equals(today.minusDays(1))) {
            return "Ayer";
        }
        String label = day.getDayOfMonth() + " de " + day.getMonth().getDisplayName(TextStyle.FULL, SPANISH);
        return day.getYear() == today.getYear() ? label : label + " de " + day.getYear();
    }
}
