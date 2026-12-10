package com.galileobank.movements.infrastructure;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.galileobank.accounts.events.FundsDeposited;
import com.galileobank.movements.application.RecordDepositMovementUseCase;
import com.galileobank.movements.application.RecordPaymentMovementUseCase;
import com.galileobank.movements.application.RecordTransferMovementsUseCase;
import com.galileobank.payments.events.PaymentCompleted;
import com.galileobank.shared.domain.Money;
import com.galileobank.transfers.events.TransferCompleted;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Los oyentes solo traducen el evento público al comando del caso de uso; la regla vive en la capa de aplicación. */
class MovementsListenersTest {

    private static final Instant NOW = Instant.parse("2026-12-06T15:42:10Z");
    private static final UUID ANA = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000a");
    private static final UUID LUIS = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000b");
    private static final UUID FROM = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000a1");
    private static final UUID TO = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000b1");
    private static final UUID OPERATION = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-000000000099");

    @Test
    void alCompletarseUnaTransferenciaSeAsientanSusMovimientos() {
        RecordTransferMovementsUseCase recordTransfer = mock(RecordTransferMovementsUseCase.class);

        new TransferCompletedListener(recordTransfer).on(new TransferCompleted(
                OPERATION, ANA, FROM, "Cuenta de ahorros •••• 4444", Money.of("100.00"), Money.of("0.25"), LUIS, TO, NOW));

        verify(recordTransfer).execute(new RecordTransferMovementsUseCase.Command(
                ANA, FROM, "Cuenta de ahorros •••• 4444", Money.of("100.00"), Money.of("0.25"), LUIS, TO));
    }

    @Test
    void alCompletarseUnPagoSeAsientaElGasto() {
        RecordPaymentMovementUseCase recordPayment = mock(RecordPaymentMovementUseCase.class);

        new PaymentCompletedListener(recordPayment).on(
                new PaymentCompleted(OPERATION, ANA, FROM, "Electricidad", Money.of("38.75"), NOW));

        verify(recordPayment).execute(
                new RecordPaymentMovementUseCase.Command(ANA, FROM, "Electricidad", Money.of("38.75")));
    }

    @Test
    void alEntrarUnDepositoSeAsientaElIngreso() {
        RecordDepositMovementUseCase recordDeposit = mock(RecordDepositMovementUseCase.class);

        new FundsDepositedListener(recordDeposit).on(
                new FundsDeposited(FROM, ANA, "Depósito en ventanilla", Money.of("250.50"), NOW));

        verify(recordDeposit).execute(
                new RecordDepositMovementUseCase.Command(ANA, FROM, "Depósito en ventanilla", Money.of("250.50")));
    }
}
