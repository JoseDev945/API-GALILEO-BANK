package com.galileobank.payments.events;

import com.galileobank.shared.domain.DomainEvent;
import com.galileobank.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;

/**
 * Se cobró un pago programado: el dinero ya salió de la cuenta del cliente hacia el proveedor. Es el contrato
 * público del módulo de pagos hacia los demás; hoy lo escucha {@code movements} para asentar el gasto.
 *
 * @param title  nombre del servicio pagado (p. ej. «Electricidad»); no lleva la referencia del cliente con el proveedor
 * @param amount lo que se pagó (mayor que cero)
 */
public record PaymentCompleted(
        UUID paymentId, UUID ownerId, UUID fromAccountId, String title, Money amount, Instant occurredAt)
        implements DomainEvent {
}
