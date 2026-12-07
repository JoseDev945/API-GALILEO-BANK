package com.galileobank.identity.events;

import com.galileobank.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * El cliente cambió su contraseña. Contrato público de identidad hacia los demás módulos (p. ej. notificaciones
 * avisa al cliente por si no fue él).
 *
 * @param userId id de la cuenta de acceso; no incluye la contraseña ni datos personales
 */
public record PasswordChanged(UUID userId, Instant occurredAt) implements DomainEvent {
}
