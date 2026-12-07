package com.galileobank.payments.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.galileobank.accounts.application.MoveFundsUseCase;
import com.galileobank.accounts.domain.AccountErrors;
import com.galileobank.movements.application.RecordMovementUseCase;
import com.galileobank.payments.domain.PaymentReceipt;
import com.galileobank.payments.domain.ScheduledPayment;
import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.Money;
import com.galileobank.shared.domain.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PayScheduledPaymentUseCaseTest {

    private static final UUID ANA = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000a");
    private static final UUID PAYMENT_ID = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000e1");
    private static final UUID ACCOUNT = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000a1");
    private static final Instant NOW = Instant.parse("2026-12-06T15:42:10Z");
    private static final ScheduledPayment PAYMENT = new ScheduledPayment(PAYMENT_ID, ANA, "electricidad",
            "Electricidad", "NIS-0045123", Money.of("38.75"), LocalDate.of(2026, 12, 10), NOW);

    private final ScheduledPaymentRepository payments = mock(ScheduledPaymentRepository.class);
    private final MoveFundsUseCase moveFunds = mock(MoveFundsUseCase.class);
    private final RecordMovementUseCase recordMovement = mock(RecordMovementUseCase.class);
    private final PayScheduledPaymentUseCase pay =
            new PayScheduledPaymentUseCase(payments, moveFunds, recordMovement, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void cobraSinComisionHaciaFueraDelBancoYAsientaElGasto() {
        when(payments.removeByIdAndOwner(PAYMENT_ID, ANA)).thenReturn(Optional.of(PAYMENT));

        PaymentReceipt receipt = pay.execute(ANA, PAYMENT_ID, ACCOUNT);

        var order = inOrder(payments, moveFunds, recordMovement);
        order.verify(payments).removeByIdAndOwner(PAYMENT_ID, ANA); // primero se reclama
        order.verify(moveFunds).execute(eq(ANA), eq(ACCOUNT), any(MoveFundsUseCase.Target.OtherBank.class),
                eq(Money.of("38.75")), eq(Money.ZERO));
        order.verify(recordMovement).execute(ANA, ACCOUNT, "Pago de Electricidad", "Servicios", Money.of("-38.75"));
        verify(payments, never()).save(any());
        assertThat(receipt).isEqualTo(new PaymentReceipt(
                PAYMENT_ID, "Electricidad", "NIS-0045123", Money.of("38.75"), ACCOUNT, NOW));
    }

    @Test
    void unPagoAjenoInexistenteOYaCobradoEs404SinTocarElDinero() {
        when(payments.removeByIdAndOwner(PAYMENT_ID, ANA)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> pay.execute(ANA, PAYMENT_ID, ACCOUNT))
                .isInstanceOfSatisfying(NotFoundException.class,
                        e -> assertThat(e.code()).isEqualTo("PAGO_NO_ENCONTRADO"));
        verify(moveFunds, never()).execute(any(), any(), any(), any(), any());
        verify(recordMovement, never()).execute(any(), any(), any(), any(), any());
    }

    @Test
    void siElCobroFallaElPagoVuelveALaListaYNoSeAsientaNada() {
        when(payments.removeByIdAndOwner(PAYMENT_ID, ANA)).thenReturn(Optional.of(PAYMENT));
        when(moveFunds.execute(any(), any(), any(), any(), any())).thenThrow(AccountErrors.insufficientFunds());

        assertThatThrownBy(() -> pay.execute(ANA, PAYMENT_ID, ACCOUNT))
                .isInstanceOfSatisfying(BusinessRuleException.class,
                        e -> assertThat(e.code()).isEqualTo("SALDO_INSUFICIENTE"));
        verify(payments).save(PAYMENT);
        verify(recordMovement, never()).execute(any(), any(), any(), any(), any());
    }
}
