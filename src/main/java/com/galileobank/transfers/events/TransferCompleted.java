package com.galileobank.transfers.events;

import com.galileobank.shared.domain.DomainEvent;
import com.galileobank.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;

/**
 * Se ejecutó una transferencia: el dinero ya salió de la cuenta de origen. Es el contrato público del módulo de
 * transferencias hacia los demás; hoy lo escucha {@code movements} para asentar lo que verá cada cliente en su
 * estado de cuenta.
 *
 * <p>Describe <i>qué pasó</i>, no qué asientos crear: cada oyente decide qué hacer con ello. No lleva el número
 * completo de la cuenta destino, solo la etiqueta que ya se le muestra al cliente.
 *
 * @param destination        cómo se le muestra el destino al que paga (p. ej. «Cuenta de ahorros •••• 4444»)
 * @param amount             lo que recibe el destino
 * @param fee                comisión que pagó el cliente además del monto (puede ser cero)
 * @param recipientId        cliente de Galileo BANK que recibió el dinero; nulo si salió a otro banco
 * @param recipientAccountId cuenta que recibió el dinero; nulo si salió a otro banco
 */
public record TransferCompleted(
        UUID transferId, UUID payerId, UUID fromAccountId, String destination, Money amount, Money fee,
        UUID recipientId, UUID recipientAccountId, Instant occurredAt) implements DomainEvent {
}
