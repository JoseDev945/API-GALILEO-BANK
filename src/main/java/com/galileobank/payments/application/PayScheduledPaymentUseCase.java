package com.galileobank.payments.application;

import com.galileobank.accounts.application.MoveFundsUseCase;
import com.galileobank.movements.application.RecordMovementUseCase;
import com.galileobank.payments.domain.PaymentErrors;
import com.galileobank.payments.domain.PaymentReceipt;
import com.galileobank.payments.domain.ScheduledPayment;
import com.galileobank.shared.domain.Money;
import java.time.Clock;
import java.util.UUID;

/**
 * Caso de uso: cobrar un pago programado de una cuenta de depósito del cliente.
 *
 * <p>Orquesta dos módulos sin tocar sus entrañas: {@code accounts} descuenta el saldo (y protege que no se
 * sobregire) y {@code movements} lo asienta en el estado de cuenta. El dinero sale hacia el proveedor, que no es
 * una cuenta de Galileo BANK, y no hay comisión.
 *
 * <p><b>Doble cobro:</b> el pago se «reclama» primero con una operación atómica ({@code removeByIdAndOwner}). Si
 * el cliente toca dos veces el botón, solo una petición recibe el pago y la otra responde 404; el dinero nunca
 * se descuenta dos veces. Si el cobro falla (saldo insuficiente, cuenta inválida) el pago se devuelve a la lista.
 */
public class PayScheduledPaymentUseCase {

    private static final String CATEGORY_SERVICES = "Servicios";

    private final ScheduledPaymentRepository payments;
    private final MoveFundsUseCase moveFunds;
    private final RecordMovementUseCase recordMovement;
    private final Clock clock;

    public PayScheduledPaymentUseCase(
            ScheduledPaymentRepository payments, MoveFundsUseCase moveFunds, RecordMovementUseCase recordMovement,
            Clock clock) {
        this.payments = payments;
        this.moveFunds = moveFunds;
        this.recordMovement = recordMovement;
        this.clock = clock;
    }

    public PaymentReceipt execute(UUID ownerId, UUID paymentId, UUID fromAccountId) {
        ScheduledPayment payment = payments.removeByIdAndOwner(paymentId, ownerId)
                .orElseThrow(PaymentErrors::notFound);
        try {
            moveFunds.execute(ownerId, fromAccountId, new MoveFundsUseCase.Target.OtherBank(), payment.amount(), Money.ZERO);
        } catch (RuntimeException failed) {
            // El dinero no se movió: el pago vuelve a «Próximos pagos» para que el cliente pueda reintentar.
            payments.save(payment);
            throw failed;
        }
        recordMovement.execute(ownerId, fromAccountId, "Pago de " + payment.title(), CATEGORY_SERVICES,
                payment.amount().negate());
        return new PaymentReceipt(payment.id(), payment.title(), payment.reference(), payment.amount(), fromAccountId,
                clock.instant());
    }
}
