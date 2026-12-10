package com.galileobank.payments.domain;

import com.galileobank.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;

/**
 * Comprobante de un pago ya cobrado: lo que se le devuelve al cliente en el momento y lo que alimenta su historial
 * de pagos. El rastro en el estado de cuenta sigue siendo el movimiento.
 *
 * @param paymentId id que tenía el pago programado
 * @param ownerId   el cliente que pagó; sirve para que cada uno vea solo su historial
 * @param reference contrato, NIS o teléfono ante el proveedor
 */
public record PaymentReceipt(
        UUID paymentId, UUID ownerId, String title, String reference, Money amount, UUID fromAccountId, Instant paidAt) {
}
