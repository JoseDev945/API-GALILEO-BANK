package com.galileobank.notifications.infrastructure;

import com.galileobank.notifications.application.NotifyPaymentDueUseCase;
import com.galileobank.payments.events.PaymentDueSoon;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Reacciona a «un pago está por vencer»: lo pone en la bandeja del cliente. Solo conoce el evento público de pagos. */
@Component
class PaymentDueSoonListener {

    private final NotifyPaymentDueUseCase notifyPaymentDue;

    PaymentDueSoonListener(NotifyPaymentDueUseCase notifyPaymentDue) {
        this.notifyPaymentDue = notifyPaymentDue;
    }

    @EventListener
    void on(PaymentDueSoon event) {
        notifyPaymentDue.execute(new NotifyPaymentDueUseCase.Command(event.ownerId(), event.title(),
                event.amount().amount(), event.daysUntilDue(), event.occurredAt()));
    }
}
