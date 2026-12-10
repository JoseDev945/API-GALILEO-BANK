package com.galileobank.payments.application;

import java.time.ZoneId;
import java.util.Objects;

/**
 * Cuándo se considera que un pago está «por vencer».
 *
 * @param daysBefore con cuántos días de anticipación se avisa (0 = solo el día del vencimiento)
 * @param zone       zona del banco: el vencimiento es una fecha de calendario de Panamá, no del servidor
 */
public record PaymentReminderPolicy(int daysBefore, ZoneId zone) {

    public static final int MAX_DAYS_BEFORE = 30;

    public PaymentReminderPolicy {
        Objects.requireNonNull(zone, "La zona no puede ser nula");
        if (daysBefore < 0 || daysBefore > MAX_DAYS_BEFORE) {
            throw new IllegalArgumentException("Los días de anticipación deben estar entre 0 y " + MAX_DAYS_BEFORE);
        }
    }
}
