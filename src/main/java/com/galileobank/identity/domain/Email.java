package com.galileobank.identity.domain;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Correo electrónico ya validado y normalizado (sin espacios y en minúsculas).
 *
 * <p>Normalizar al crearlo evita que {@code Ana@Correo.com} y {@code ana@correo.com} se
 * traten como dos cuentas distintas.
 */
public record Email(String value) {

    /** Misma regla que aplica el front: algo@dominio.ext, sin espacios. */
    public static final String PATTERN = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";

    private static final Pattern COMPILED = Pattern.compile(PATTERN);

    public Email {
        Objects.requireNonNull(value, "El correo no puede ser nulo");
        value = value.trim().toLowerCase(Locale.ROOT);
        if (!COMPILED.matcher(value).matches()) {
            throw new IllegalArgumentException("Correo electrónico inválido");
        }
    }

    /**
     * Versión ofuscada para mostrar al usuario ({@code ana•••@correo.com}): confirma a dónde
     * se envió el código sin exponer la dirección completa a quien mire la pantalla.
     */
    public String masked() {
        int at = value.indexOf('@');
        String local = value.substring(0, at);
        return local.substring(0, Math.min(3, local.length())) + "•••" + value.substring(at);
    }

    @Override
    public String toString() {
        return value;
    }
}
