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

    /**
     * Regla del front: algo@dominio.ext, sin espacios.
     *
     * <p><b>Seguridad (ReDoS):</b> la primera etiqueta del dominio excluye el punto ({@code [^@\s.]}), así
     * el primer punto es siempre el separador y hay una sola forma de partir el texto: evaluación lineal.
     * Con {@code [^@\s]+\.[^@\s]+} un atacante podía enviar miles de {@code "!."} y disparar el CPU
     * (hallazgo de CodeQL {@code java/polynomial-redos}). Tampoco se usan grupos repetidos, que en
     * Java consumen pila y con entradas enormes lanzan {@code StackOverflowError}.
     * Se rechazan etiquetas vacías al inicio del dominio ({@code a@.com}, {@code a@b..com}).
     */
    public static final String PATTERN = "^[^@\\s]+@[^@\\s.]+\\.[^@\\s.][^@\\s]*$";

    /** Largo máximo de una dirección de correo según el RFC 5321. */
    private static final int MAX_LENGTH = 254;

    private static final Pattern COMPILED = Pattern.compile(PATTERN);

    public Email {
        Objects.requireNonNull(value, "El correo no puede ser nulo");
        value = value.trim().toLowerCase(Locale.ROOT);
        // Se corta por largo ANTES de evaluar la expresión regular: acota el trabajo de entradas hostiles.
        if (value.length() > MAX_LENGTH || !COMPILED.matcher(value).matches()) {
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
