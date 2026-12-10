package com.galileobank.payments.application;

import com.galileobank.accounts.api.AccountsApi;
import com.galileobank.payments.domain.PaymentErrors;
import com.galileobank.payments.domain.PaymentReceipt;
import com.galileobank.payments.domain.ScheduledPayment;
import com.galileobank.payments.events.PaymentCompleted;
import com.galileobank.shared.domain.EventPublisher;
import com.galileobank.shared.domain.Money;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Caso de uso: cobrar un pago programado de una cuenta de depósito del cliente.
 *
 * <p>{@code accounts} descuenta el saldo (y protege que no se sobregire) por su API; después se publica
 * {@link PaymentCompleted} y {@code movements} lo asienta en el estado de cuenta. El dinero sale hacia el proveedor,
 * que no es una cuenta de Galileo BANK, y no hay comisión.
 *
 * <p><b>Doble cobro:</b> el pago se «reclama» primero con una operación atómica ({@code removeByIdAndOwner}). Si
 * el cliente toca dos veces el botón, solo una petición recibe el pago y la otra responde 404; el dinero nunca
 * se descuenta dos veces. Si el cobro falla (saldo insuficiente, cuenta inválida) el pago se devuelve a la lista.
 */
public class PayScheduledPaymentUseCase {

    private final ScheduledPaymentRepository payments;
    private final AccountsApi accounts;
    private final PaymentReceiptRepository receipts;
    private final EventPublisher events;
    private final Clock clock;

    public PayScheduledPaymentUseCase(
            ScheduledPaymentRepository payments, AccountsApi accounts, PaymentReceiptRepository receipts,
            EventPublisher events, Clock clock) {
        this.payments = payments;
        this.accounts = accounts;
        this.receipts = receipts;
        this.events = events;
        this.clock = clock;
    }

    public PaymentReceipt execute(UUID ownerId, UUID paymentId, UUID fromAccountId) {
        ScheduledPayment payment = payments.removeByIdAndOwner(paymentId, ownerId)
                .orElseThrow(PaymentErrors::notFound);
        try {
            accounts.moveFunds(ownerId, fromAccountId, new AccountsApi.Target.OtherBank(), payment.amount(), Money.ZERO);
        } catch (RuntimeException failed) {
            // El dinero no se movió: el pago vuelve a «Próximos pagos» para que el cliente pueda reintentar.
            payments.save(payment);
            throw failed;
        }
        Instant paidAt = clock.instant();
        PaymentReceipt receipt = new PaymentReceipt(payment.id(), ownerId, payment.title(), payment.reference(),
                payment.amount(), fromAccountId, paidAt);
        receipts.save(receipt); // el historial queda antes de avisar a los demás módulos
        events.publish(new PaymentCompleted(
                payment.id(), ownerId, fromAccountId, payment.title(), payment.amount(), paidAt));
        return receipt;
    }
}
