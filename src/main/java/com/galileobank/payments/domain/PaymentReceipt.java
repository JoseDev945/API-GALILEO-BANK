package com.galileobank.payments.domain;

import com.galileobank.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;

/**
 * Comprobante de un pago ya cobrado. No se guarda aparte: el rastro permanente es el movimiento del estado de
 * cuenta; esto es lo que se le devuelve al cliente en el momento.
 *
 * @param paymentId id que tenía el pago programado
 * @param reference contrato, NIS o teléfono ante el proveedor
 */
public record PaymentReceipt(
        UUID paymentId, String title, String reference, Money amount, UUID fromAccountId, Instant paidAt) {
}
