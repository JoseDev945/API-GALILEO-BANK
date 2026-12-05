package com.galileobank.identity.application;

import java.time.Duration;

/**
 * Regla del límite de intentos de inicio de sesión: como máximo {@code maxAttempts} intentos por
 * usuario dentro de una ventana de {@code window}; al superarlo se bloquea hasta que la ventana
 * termine.
 *
 * @param maxAttempts intentos permitidos por ventana (al menos 1)
 * @param window      duración de la ventana, que empieza en el primer intento (mayor que cero)
 */
public record LoginAttemptPolicy(int maxAttempts, Duration window) {

    public LoginAttemptPolicy {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts debe ser al menos 1");
        }
        if (window == null || window.isZero() || window.isNegative()) {
            throw new IllegalArgumentException("window debe ser una duración positiva");
        }
    }
}
