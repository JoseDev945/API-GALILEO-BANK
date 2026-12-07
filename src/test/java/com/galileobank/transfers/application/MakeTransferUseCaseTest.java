package com.galileobank.transfers.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.galileobank.accounts.application.MoveFundsUseCase;
import com.galileobank.accounts.application.MoveFundsUseCase.Credited;
import com.galileobank.accounts.application.MoveFundsUseCase.Target;
import com.galileobank.movements.application.RecordMovementUseCase;
import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.Money;
import com.galileobank.transfers.domain.Transfer;
import com.galileobank.transfers.domain.TransferMode;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class MakeTransferUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-06T15:42:10Z");
    private static final UUID ANA = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000a");
    private static final UUID LUIS = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000b");
    private static final UUID FROM = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000a1");
    private static final UUID TO = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000b1");
    private static final UUID TRANSFER_ID = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-000000000099");

    private final MoveFundsUseCase moveFunds = mock(MoveFundsUseCase.class);
    private final RecordMovementUseCase recordMovement = mock(RecordMovementUseCase.class);
    private final TransferRepository transfers = mock(TransferRepository.class);
    private final ReferenceGenerator references = mock(ReferenceGenerator.class);
    private final MakeTransferUseCase useCase = new MakeTransferUseCase(
            moveFunds, recordMovement, transfers, references, () -> TRANSFER_ID, Clock.fixed(NOW, ZoneOffset.UTC));

    private static MakeTransferCommand command(TransferMode mode, String destination, String amount) {
        return new MakeTransferCommand(ANA, mode, FROM, destination, Money.of(amount), "alquiler");
    }

    private static MoveFundsUseCase.Result moved(Credited credited) {
        return new MoveFundsUseCase.Result(FROM, "1111", "Cuenta de ahorros", Money.of("50.00"), credited);
    }

    @Test
    void aUnTerceroMueveElDineroYAsientaUnMovimientoParaCadaCliente() {
        when(references.next()).thenReturn("GB48210397");
        when(transfers.existsByReference("GB48210397")).thenReturn(false);
        when(moveFunds.execute(ANA, FROM, new Target.AccountNumber("4444444444"), Money.of("100.00"), Money.ZERO))
                .thenReturn(moved(new Credited(LUIS, TO, "4444", "Cuenta de ahorros")));

        Transfer result = useCase.execute(command(TransferMode.TERCEROS, " 4444444444 ", "100.00"));

        assertThat(result.id()).isEqualTo(TRANSFER_ID);
        assertThat(result.reference()).isEqualTo("GB48210397");
        assertThat(result.destination()).isEqualTo("Cuenta de ahorros •••• 4444");
        assertThat(result.destination()).doesNotContain("4444444444"); // el número completo no se guarda
        assertThat(result.fee()).isEqualTo(Money.ZERO);
        assertThat(result.total()).isEqualTo(Money.of("100.00"));
        assertThat(result.occurredAt()).isEqualTo(NOW);
        verify(transfers).save(result);
        verify(recordMovement).execute(ANA, FROM, "Transferencia a Cuenta de ahorros •••• 4444", "Transferencia",
                Money.of("-100.00"));
        verify(recordMovement).execute(LUIS, TO, "Transferencia recibida", "Ingreso", Money.of("100.00"));
    }

    @Test
    void aOtroBancoCobraLaComisionDelServidorYSoloAsientaElMovimientoDelQuePaga() {
        when(references.next()).thenReturn("GB00000001");
        when(moveFunds.execute(ANA, FROM, new Target.OtherBank(), Money.of("10.00"), Money.of("0.25")))
                .thenReturn(moved(null));

        Transfer result = useCase.execute(command(TransferMode.OTROS, "  Banco Ejemplo 0012345 ", "10.00"));

        assertThat(result.destination()).isEqualTo("Banco Ejemplo 0012345");
        assertThat(result.fee()).isEqualTo(Money.of("0.25"));
        assertThat(result.total()).isEqualTo(Money.of("10.25"));
        verify(recordMovement).execute(ANA, FROM, "Transferencia a Banco Ejemplo 0012345", "Transferencia",
                Money.of("-10.25"));
        verify(recordMovement, times(1)).execute(any(), any(), any(), any(), any());
    }

    @Test
    void entreCuentasPropiasAsientaLaSalidaYLaEntradaDelMismoCliente() {
        when(references.next()).thenReturn("GB00000002");
        when(moveFunds.execute(ANA, FROM, new Target.OwnAccount(TO), Money.of("5.00"), Money.ZERO))
                .thenReturn(moved(new Credited(ANA, TO, "2222", "Cuenta corriente")));

        useCase.execute(command(TransferMode.PROPIAS, TO.toString(), "5.00"));

        verify(recordMovement).execute(ANA, FROM, "Transferencia a Cuenta corriente •••• 2222", "Transferencia",
                Money.of("-5.00"));
        verify(recordMovement).execute(ANA, TO, "Transferencia recibida", "Ingreso", Money.of("5.00"));
    }

    @Test
    void siLaReferenciaYaExisteGeneraOtra() {
        when(references.next()).thenReturn("GB11111111", "GB22222222");
        when(transfers.existsByReference("GB11111111")).thenReturn(true);
        when(moveFunds.execute(any(), any(), any(), any(), any())).thenReturn(moved(null));

        assertThat(useCase.execute(command(TransferMode.OTROS, "Banco Ejemplo", "1")).reference())
                .isEqualTo("GB22222222");
    }

    @Test
    void siNoLograReferenciaUnicaFallaSinAsentarNada() {
        when(references.next()).thenReturn("GB11111111");
        when(transfers.existsByReference(any())).thenReturn(true);
        when(moveFunds.execute(any(), any(), any(), any(), any())).thenReturn(moved(null));

        assertThatThrownBy(() -> useCase.execute(command(TransferMode.OTROS, "Banco Ejemplo", "1")))
                .isInstanceOf(IllegalStateException.class);
        verify(transfers, never()).save(any());
    }

    @Test
    void siLasCuentasRechazanElMovimientoNoSeAsientaNiSeGuardaNada() {
        BusinessRuleException sinSaldo = new BusinessRuleException("SALDO_INSUFICIENTE", "no alcanza");
        when(moveFunds.execute(any(), any(), any(), any(), any())).thenThrow(sinSaldo);

        assertThatThrownBy(() -> useCase.execute(command(TransferMode.OTROS, "Banco Ejemplo", "999")))
                .isSameAs(sinSaldo);
        verifyNoInteractions(recordMovement, transfers);
    }

    @Test
    void unDestinoMalFormadoSeRechazaConElMismoErrorGenericoSinTocarLasCuentas() {
        for (var invalido : new Object[][] {
                {TransferMode.PROPIAS, "no-es-un-id"},
                {TransferMode.PROPIAS, ""},
                {TransferMode.TERCEROS, "123"},
                {TransferMode.TERCEROS, "12345678901"},
                {TransferMode.TERCEROS, "44444x4444"},
                {TransferMode.OTROS, "ab"},
                {TransferMode.OTROS, "x".repeat(61)}}) {
            assertThatThrownBy(() -> useCase.execute(command((TransferMode) invalido[0], (String) invalido[1], "1")))
                    .isInstanceOfSatisfying(BusinessRuleException.class,
                            e -> assertThat(e.code()).isEqualTo("DESTINO_NO_VALIDO"));
        }
        assertThatThrownBy(() -> useCase.execute(command(TransferMode.TERCEROS, null, "1")))
                .isInstanceOf(BusinessRuleException.class);
        verifyNoInteractions(moveFunds, recordMovement, transfers);
    }

    @Test
    void laComisionLaPonePorElModoNuncaElCliente() {
        when(references.next()).thenReturn("GB00000003");
        when(moveFunds.execute(eq(ANA), eq(FROM), any(), any(), any())).thenReturn(moved(null));
        ArgumentCaptor<Money> fee = ArgumentCaptor.forClass(Money.class);

        useCase.execute(command(TransferMode.OTROS, "Banco Ejemplo", "1"));

        verify(moveFunds).execute(eq(ANA), eq(FROM), any(), any(), fee.capture());
        assertThat(fee.getValue()).isEqualTo(TransferMode.OTROS.fee());
    }
}
