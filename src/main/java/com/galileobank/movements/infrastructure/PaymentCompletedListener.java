package com.galileobank.movements.infrastructure;

import com.galileobank.movements.application.RecordPaymentMovementUseCase;
import com.galileobank.payments.events.PaymentCompleted;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Reacciona al evento de pagos: asienta el gasto. Solo conoce el evento público, no sus clases internas. */
@Component
class PaymentCompletedListener {

    private final RecordPaymentMovementUseCase recordPayment;

    PaymentCompletedListener(RecordPaymentMovementUseCase recordPayment) {
        this.recordPayment = recordPayment;
    }

    @EventListener
    void on(PaymentCompleted event) {
        recordPayment.execute(new RecordPaymentMovementUseCase.Command(
                event.ownerId(), event.fromAccountId(), event.title(), event.amount()));
    }
}
