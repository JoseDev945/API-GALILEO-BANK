package com.galileobank.movements.application;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import com.galileobank.shared.domain.Money;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RecordOperationMovementsUseCasesTest {

    private static final UUID ANA = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000a");
    private static final UUID LUIS = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000b");
    private static final UUID FROM = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000a1");
    private static final UUID TO = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000b1");

    private final RecordMovementUseCase recordMovement = mock(RecordMovementUseCase.class);

    @Test
    void unaTransferenciaATerceroAsientaUnaLineaParaElQuePagaYOtraDeIngresoParaElQueRecibe() {
        new RecordTransferMovementsUseCase(recordMovement).execute(new RecordTransferMovementsUseCase.Command(
                ANA, FROM, "Cuenta de ahorros •••• 4444", Money.of("100.00"), Money.ZERO, LUIS, TO));

        verify(recordMovement).execute(ANA, FROM, "Transferencia a Cuenta de ahorros •••• 4444", "Transferencia",
                Money.of("-100.00"));
        verify(recordMovement).execute(LUIS, TO, "Transferencia recibida", "Ingreso", Money.of("100.00"));
        verifyNoMoreInteractions(recordMovement);
    }

    @Test
    void aOtroBancoElQuePagaVeUnaSolaLineaConMontoMasComisionYNadieRecibe() {
        new RecordTransferMovementsUseCase(recordMovement).execute(new RecordTransferMovementsUseCase.Command(
                ANA, FROM, "Banco Ejemplo 0012345", Money.of("10.00"), Money.of("0.25"), null, null));

        verify(recordMovement).execute(ANA, FROM, "Transferencia a Banco Ejemplo 0012345", "Transferencia",
                Money.of("-10.25"));
        verifyNoMoreInteractions(recordMovement);
    }

    @Test
    void entreCuentasPropiasElMismoClienteVeLaSalidaYLaEntrada() {
        new RecordTransferMovementsUseCase(recordMovement).execute(new RecordTransferMovementsUseCase.Command(
                ANA, FROM, "Cuenta corriente •••• 2222", Money.of("5.00"), Money.ZERO, ANA, TO));

        verify(recordMovement).execute(ANA, FROM, "Transferencia a Cuenta corriente •••• 2222", "Transferencia",
                Money.of("-5.00"));
        verify(recordMovement).execute(ANA, TO, "Transferencia recibida", "Ingreso", Money.of("5.00"));
    }

    @Test
    void unDepositoAsientaUnIngresoPositivoConElConceptoDelCanal() {
        new RecordDepositMovementUseCase(recordMovement).execute(
                new RecordDepositMovementUseCase.Command(ANA, FROM, "Depósito en ventanilla", Money.of("250.50")));

        verify(recordMovement).execute(ANA, FROM, "Depósito en ventanilla", "Ingreso", Money.of("250.50"));
        verifyNoMoreInteractions(recordMovement);
    }

    @Test
    void unPagoDeServicioAsientaElGastoEnNegativoConLaCategoriaServicios() {
        new RecordPaymentMovementUseCase(recordMovement).execute(
                new RecordPaymentMovementUseCase.Command(ANA, FROM, "Electricidad", Money.of("38.75")));

        verify(recordMovement).execute(ANA, FROM, "Pago de Electricidad", "Servicios", Money.of("-38.75"));
        verifyNoMoreInteractions(recordMovement);
    }
}
