package com.galileobank.identity.web;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;

/**
 * Texto relativo para «Último cambio: …» de la pantalla de seguridad: «hoy», «ayer», «hace 5 días»,
 * «hace 3 meses», «hace 1 año». Los días se cuentan en la zona del banco (Panamá).
 */
final class RelativeTime {

    private static final ZoneId BANK_ZONE = ZoneId.of("America/Panama");

    private RelativeTime() {
    }

    static String of(Instant when, Clock clock) {
        LocalDate day = when.atZone(BANK_ZONE).toLocalDate();
        LocalDate today = LocalDate.now(clock.withZone(BANK_ZONE));
        if (!day.isBefore(today)) {
            return "hoy";
        }
        Period period = Period.between(day, today);
        if (period.getYears() >= 1) {
            return "hace " + period.getYears() + (period.getYears() == 1 ? " año" : " años");
        }
        if (period.getMonths() >= 1) {
            return "hace " + period.getMonths() + (period.getMonths() == 1 ? " mes" : " meses");
        }
        long days = period.getDays();
        return days == 1 ? "ayer" : "hace " + days + " días";
    }
}
