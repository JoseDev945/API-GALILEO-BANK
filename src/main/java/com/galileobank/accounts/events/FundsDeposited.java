package com.galileobank.accounts.events;

import com.galileobank.shared.domain.DomainEvent;
import com.galileobank.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;

/**
 * Entró dinero a una cuenta de depósito desde fuera del banco (ventanilla, cajero, red interbancaria…). Es el
 * contrato público del módulo de cuentas hacia los demás; hoy lo escucha {@code movements} para asentar el ingreso.
 * No se usa para transferencias entre cuentas, que ya tienen su propio evento.
 *
 * @param concept cómo se le muestra al cliente (p. ej. «Depósito en ventanilla»)
 * @param amount  lo que entró (mayor que cero)
 */
public record FundsDeposited(UUID accountId, UUID ownerId, String concept, Money amount, Instant occurredAt)
        implements DomainEvent {
}
