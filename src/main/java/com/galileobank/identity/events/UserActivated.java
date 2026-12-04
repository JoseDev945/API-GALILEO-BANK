package com.galileobank.identity.events;

import com.galileobank.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * La cuenta confirmó su correo y quedó activa. Es el contrato público del módulo de identidad hacia
 * los demás (p. ej. el módulo de cuentas abre la cuenta de ahorros al recibirlo).
 *
 * @param userId id de la cuenta de acceso; no incluye datos personales
 */
public record UserActivated(UUID userId, Instant occurredAt) implements DomainEvent {
}
