package com.galileobank.shared.domain;

import java.time.Duration;

/**
 * Se pidió la misma operación demasiado pronto (p. ej. reenviar un código antes de que termine
 * la espera). Se traduce a HTTP 429 con la cabecera {@code Retry-After}, para que el front sepa
 * cuántos segundos esperar en lugar de adivinar.
 */
public class RateLimitedException extends DomainException {

    private static final long serialVersionUID = 1L;

    private final Duration retryAfter;

    public RateLimitedException(String code, String message, Duration retryAfter) {
        super(code, message);
        this.retryAfter = retryAfter;
    }

    /** Tiempo que el cliente debe esperar antes de volver a intentarlo. */
    public Duration retryAfter() {
        return retryAfter;
    }
}
