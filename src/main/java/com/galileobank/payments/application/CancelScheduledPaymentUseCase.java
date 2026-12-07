package com.galileobank.payments.application;

import com.galileobank.payments.domain.PaymentErrors;
import java.util.UUID;

/** Caso de uso: cancelar un pago programado que el cliente ya no quiere. */
public class CancelScheduledPaymentUseCase {

    private final ScheduledPaymentRepository payments;

    public CancelScheduledPaymentUseCase(ScheduledPaymentRepository payments) {
        this.payments = payments;
    }

    /** Un pago ajeno responde igual que uno inexistente ({@code PAGO_NO_ENCONTRADO}). */
    public void execute(UUID ownerId, UUID paymentId) {
        if (payments.removeByIdAndOwner(paymentId, ownerId).isEmpty()) {
            throw PaymentErrors.notFound();
        }
    }
}
