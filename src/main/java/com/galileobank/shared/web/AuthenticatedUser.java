package com.galileobank.shared.web;

import com.galileobank.shared.domain.UnauthorizedException;
import java.security.Principal;
import java.util.UUID;

/**
 * Obtiene el id del cliente autenticado a partir del {@link Principal} de la petición.
 *
 * <p>El token JWT lleva el id de la cuenta en {@code sub}; Spring lo expone como nombre del principal.
 * Se usa {@code Principal} (API estándar de servlets) para que los controladores no dependan de
 * clases de Spring Security. Los casos de uso reciben siempre este id como parámetro: así un cliente
 * nunca puede pedir datos de otro cambiando un id en la URL.
 */
public final class AuthenticatedUser {

    private AuthenticatedUser() {
    }

    public static UUID idOf(Principal principal) {
        if (principal == null) {
            throw unauthenticated();
        }
        try {
            return UUID.fromString(principal.getName());
        } catch (IllegalArgumentException e) {
            throw unauthenticated(); // un token con un sujeto que no es un id nuestro no es válido
        }
    }

    private static UnauthorizedException unauthenticated() {
        return new UnauthorizedException("NO_AUTENTICADO", "Tu sesión no es válida o venció. Inicia sesión de nuevo.");
    }
}
