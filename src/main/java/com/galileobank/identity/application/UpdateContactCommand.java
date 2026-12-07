package com.galileobank.identity.application;

import com.galileobank.identity.domain.Email;
import java.util.UUID;

/**
 * Cambios de contacto de un cliente. Un campo {@code null} significa "no cambiar".
 * El {@code userId} sale del token, nunca del cuerpo de la petición.
 */
public record UpdateContactCommand(UUID userId, Email correo, String codigoPais, String celular, String direccion) {
}
