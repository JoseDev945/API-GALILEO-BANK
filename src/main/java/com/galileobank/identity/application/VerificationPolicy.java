package com.galileobank.identity.application;

import java.time.Duration;

/**
 * Reglas de la verificación por correo.
 *
 * @param codeTtl        cuánto vive un código antes de expirar
 * @param resendCooldown espera mínima entre un envío y el siguiente al mismo correo
 * @param maxAttempts    intentos fallidos permitidos antes de bloquear el código
 */
public record VerificationPolicy(Duration codeTtl, Duration resendCooldown, int maxAttempts) {
}
