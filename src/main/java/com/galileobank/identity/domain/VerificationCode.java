package com.galileobank.identity.domain;

import java.time.Duration;
import java.time.Instant;

/**
 * Código de un solo uso que confirma que el cliente controla su correo.
 *
 * <p>Se guarda el <b>hash</b> del código (nunca el código en claro) y cuenta los intentos
 * fallidos, porque un código de 6 dígitos solo es seguro si se limita cuántas veces se puede probar.
 *
 * @param correo     correo al que se envió el código (identifica la verificación)
 * @param codeHash   hash del código
 * @param expiresAt  momento a partir del cual deja de ser válido
 * @param attempts   intentos fallidos acumulados
 * @param sentAt     cuándo se envió, para limitar los reenvíos
 */
public record VerificationCode(Email correo, String codeHash, Instant expiresAt, int attempts, Instant sentAt) {

    /** Emite un código nuevo, sin intentos fallidos. */
    public static VerificationCode issue(Email correo, String codeHash, Instant now, Duration validFor) {
        return new VerificationCode(correo, codeHash, now.plus(validFor), 0, now);
    }

    /** Un código vence exactamente en {@code expiresAt}: en ese instante ya no sirve. */
    public boolean isExpiredAt(Instant now) {
        return !now.isBefore(expiresAt);
    }

    /** Tras demasiados intentos fallidos el código se bloquea y hay que pedir uno nuevo. */
    public boolean isLocked(int maxAttempts) {
        return attempts >= maxAttempts;
    }

    /** Copia con un intento fallido más. */
    public VerificationCode withFailedAttempt() {
        return new VerificationCode(correo, codeHash, expiresAt, attempts + 1, sentAt);
    }

    /** Cuánto falta para poder pedir un reenvío; {@link Duration#ZERO} si ya se puede. */
    public Duration resendWait(Instant now, Duration cooldown) {
        Duration remaining = Duration.between(now, sentAt.plus(cooldown));
        return remaining.isNegative() ? Duration.ZERO : remaining;
    }

    @Override
    public String toString() {
        return "VerificationCode[correo=" + correo.masked() + ", expiresAt=" + expiresAt + ", attempts=" + attempts + "]";
    }
}
