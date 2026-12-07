package com.galileobank.payments.application;

import com.galileobank.payments.domain.ScheduledPayment;
import java.util.List;
import java.util.UUID;

/** Caso de uso: «Próximos pagos» del cliente, del que vence primero al que vence después. */
public class ListUpcomingPaymentsUseCase {

    private final ScheduledPaymentRepository payments;

    public ListUpcomingPaymentsUseCase(ScheduledPaymentRepository payments) {
        this.payments = payments;
    }

    /** El id sale del token, nunca de la petición: nadie ve los pagos de otro. */
    public List<ScheduledPayment> execute(UUID ownerId) {
        return payments.findByOwner(ownerId);
    }
}
