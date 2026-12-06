package com.galileobank.identity.application;

/**
 * Credencial de acceso emitida tras iniciar sesión.
 *
 * @param value            el token tal como lo envía el cliente en {@code Authorization: Bearer ...}
 * @param expiresInSeconds cuánto tiempo sirve; después hay que iniciar sesión de nuevo
 */
public record AccessToken(String value, long expiresInSeconds) {

    @Override
    public String toString() {
        return "AccessToken[expiresInSeconds=" + expiresInSeconds + "]"; // el token es un secreto
    }
}
