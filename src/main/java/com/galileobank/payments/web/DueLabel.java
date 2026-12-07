package com.galileobank.payments.web;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Texto de vencimiento de «Próximos pagos»: «Vence el 10 de dic.», «Vence hoy» o «Venció el 3 de dic.».
 *
 * <p>«Hoy» se cuenta en la zona del banco (Panamá), igual que la fecha de vencimiento.
 */
final class DueLabel {

    private static final ZoneId BANK_ZONE = ZoneId.of("America/Panama");
    // Abreviaturas fijas: las del JDK cambian según la versión («sep.» frente a «sept.»).
    private static final String[] MONTHS = {
        "ene.", "feb.", "mar.", "abr.", "may.", "jun.", "jul.", "ago.", "sep.", "oct.", "nov.", "dic."};

    private DueLabel() {
    }

    static String of(LocalDate dueDate, Clock clock) {
        LocalDate today = LocalDate.now(clock.withZone(BANK_ZONE));
        if (dueDate.equals(today)) {
            return "Vence hoy";
        }
        String date = dueDate.getDayOfMonth() + " de " + MONTHS[dueDate.getMonthValue() - 1];
        String label = (dueDate.isBefore(today) ? "Venció el " : "Vence el ") + date;
        return dueDate.getYear() == today.getYear() ? label : label + " de " + dueDate.getYear();
    }
}
