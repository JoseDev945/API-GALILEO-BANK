package com.galileobank.payments.application;

import com.galileobank.payments.domain.ScheduledPayment;
import com.galileobank.payments.events.PaymentDueSoon;
import com.galileobank.shared.domain.EventPublisher;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Caso de uso (lo dispara un proceso periódico): avisa una sola vez de cada pago programado que vence dentro de la
 * ventana de la política o que ya venció sin pagarse. Los pagos cobrados o cancelados ya no están en la lista, así
 * que nunca se recuerdan.
 */
public class RemindDuePaymentsUseCase {

    /** @param reminded avisos publicados en esta corrida; @param failed los que fallaron y se reintentarán */
    public record Result(int reminded, int failed) {
    }

    private final ScheduledPaymentRepository payments;
    private final PaymentReminderLog log;
    private final EventPublisher events;
    private final Clock clock;
    private final PaymentReminderPolicy policy;

    public RemindDuePaymentsUseCase(ScheduledPaymentRepository payments, PaymentReminderLog log,
            EventPublisher events, Clock clock, PaymentReminderPolicy policy) {
        this.payments = payments;
        this.log = log;
        this.events = events;
        this.clock = clock;
        this.policy = policy;
    }

    public Result execute() {
        LocalDate today = LocalDate.now(clock.withZone(policy.zone()));
        int reminded = 0;
        int failed = 0;
        for (ScheduledPayment payment : payments.findDueUntil(today.plusDays(policy.daysBefore()))) {
            if (!log.claim(payment.id())) {
                continue; // ya se le avisó
            }
            try {
                events.publish(new PaymentDueSoon(payment.id(), payment.ownerId(), payment.title(), payment.amount(),
                        (int) ChronoUnit.DAYS.between(today, payment.dueDate()), clock.instant()));
                reminded++;
            } catch (RuntimeException e) {
                // Un oyente falló: se libera el aviso para reintentarlo luego y no se frena a los demás pagos.
                log.release(payment.id());
                failed++;
            }
        }
        return new Result(reminded, failed);
    }
}
