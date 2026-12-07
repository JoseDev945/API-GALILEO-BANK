package com.galileobank.movements.events;

import com.galileobank.shared.domain.DomainEvent;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Se asentó un movimiento en el estado de cuenta de un cliente. Es el contrato público del módulo de movimientos
 * hacia los demás (p. ej. notificaciones avisa al cliente).
 *
 * <p>Lleva el título y el monto porque la notificación debe mostrarlos; no lleva números de cuenta ni de tarjeta.
 *
 * @param amount negativo = gasto, positivo = ingreso
 */
public record MovementRecorded(
        UUID movementId, UUID ownerId, UUID accountId, String title, BigDecimal amount, Instant occurredAt)
        implements DomainEvent {
}
