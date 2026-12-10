package com.galileobank.payments.events;

import com.galileobank.shared.domain.DomainEvent;
import com.galileobank.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;

/**
 * Un pago programado está por vencer (o ya venció sin pagarse). Cuenta <i>qué pasa</i>; qué hacer con ello lo decide
 * cada oyente (hoy {@code notifications} avisa al cliente). Se publica una sola vez por pago.
 *
 * @param title        nombre del servicio (p. ej. «Electricidad»); no lleva la referencia del cliente con el proveedor
 * @param amount       lo que hay que pagar (mayor que cero)
 * @param daysUntilDue días que faltan para el vencimiento en la fecha del banco: 0 es hoy, negativo es que ya venció
 */
public record PaymentDueSoon(
        UUID paymentId, UUID ownerId, String title, Money amount, int daysUntilDue, Instant occurredAt)
        implements DomainEvent {
}
