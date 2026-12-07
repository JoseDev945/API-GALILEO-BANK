package com.galileobank.payments.application;

import com.galileobank.payments.domain.PaymentCategory;
import com.galileobank.payments.domain.PaymentErrors;
import com.galileobank.payments.domain.ScheduledPayment;
import com.galileobank.shared.domain.IdGenerator;
import com.galileobank.shared.domain.Money;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

/**
 * Caso de uso: programar un pago de servicio para una fecha de vencimiento.
 *
 * <p>Solo lo <b>registra</b>: el dinero no se mueve hasta que el cliente lo paga.
 */
public class SchedulePaymentUseCase {

    /** Datos que manda el cliente; el dueño sale del token. */
    public record Command(UUID ownerId, String categoryId, String reference, Money amount, LocalDate dueDate) {
    }

    /** Tope de pagos pendientes por cliente: evita que una cuenta llene la memoria programando sin fin. */
    public static final int MAX_PENDING = 50;

    /** Hasta cuándo se puede programar: un año es más que cualquier ciclo de facturación. */
    private static final int MAX_DAYS_AHEAD = 366;

    /** La fecha de vencimiento es la del banco, no la del servidor. */
    private static final ZoneId BANK_ZONE = ZoneId.of("America/Panama");

    private final PaymentCategoryCatalog catalog;
    private final ScheduledPaymentRepository payments;
    private final IdGenerator ids;
    private final Clock clock;

    public SchedulePaymentUseCase(
            PaymentCategoryCatalog catalog, ScheduledPaymentRepository payments, IdGenerator ids, Clock clock) {
        this.catalog = catalog;
        this.payments = payments;
        this.ids = ids;
        this.clock = clock;
    }

    public ScheduledPayment execute(Command command) {
        PaymentCategory category = catalog.findById(command.categoryId()).orElseThrow(PaymentErrors::invalidCategory);
        LocalDate today = LocalDate.now(clock.withZone(BANK_ZONE));
        if (command.dueDate().isBefore(today) || command.dueDate().isAfter(today.plusDays(MAX_DAYS_AHEAD))) {
            throw PaymentErrors.invalidDueDate();
        }
        if (payments.findByOwner(command.ownerId()).size() >= MAX_PENDING) {
            throw PaymentErrors.limitReached(MAX_PENDING);
        }
        ScheduledPayment payment = new ScheduledPayment(ids.next(), command.ownerId(), category.id(), category.name(),
                command.reference(), command.amount(), command.dueDate(), clock.instant());
        payments.save(payment);
        return payment;
    }
}
