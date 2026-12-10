package com.galileobank.transfers.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.galileobank.accounts.api.AccountsApi;
import com.galileobank.accounts.api.AccountsApi.Credited;
import com.galileobank.accounts.api.AccountsApi.Target;
import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.EventPublisher;
import com.galileobank.shared.domain.Money;
import com.galileobank.transfers.domain.Transfer;
import com.galileobank.transfers.domain.TransferMode;
import com.galileobank.transfers.events.TransferCompleted;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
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

    private final AccountsApi accounts = mock(AccountsApi.class);
    private final EventPublisher events = mock(EventPublisher.class);
    private final TransferRepository transfers = mock(TransferRepository.class);
    private final ReferenceGenerator references = mock(ReferenceGenerator.class);
    private static final TransferLimits LIMITS =
            new TransferLimits(Money.of("5000.00"), Money.of("10000.00"), ZoneId.of("America/Panama"));
    private final MakeTransferUseCase useCase = new MakeTransferUseCase(
            accounts, events, transfers, references, () -> TRANSFER_ID, Clock.fixed(NOW, ZoneOffset.UTC), LIMITS);

    {
        // Por defecto el cliente no ha enviado nada hoy; los casos de límite lo cambian.
        when(transfers.sentOutsideOwnAccounts(any(), any(), any())).thenReturn(Money.ZERO);
    }

    private static MakeTransferCommand command(TransferMode mode, String destination, String amount) {
        return new MakeTransferCommand(ANA, mode, FROM, destination, Money.of(amount), "alquiler");
    }

    private static AccountsApi.Result moved(Credited credited) {
        return new AccountsApi.Result(FROM, "1111", "Cuenta de ahorros", Money.of("50.00"), credited);
    }

    @Test
    void aUnTerceroMueveElDineroYPublicaElEventoConPagadorYReceptor() {
        when(references.next()).thenReturn("GB48210397");
        when(transfers.existsByReference("GB48210397")).thenReturn(false);
        when(accounts.moveFunds(ANA, FROM, new Target.AccountNumber("4444444444"), Money.of("100.00"), Money.ZERO))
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
        verify(events).publish(new TransferCompleted(TRANSFER_ID, ANA, FROM, "Cuenta de ahorros •••• 4444",
                Money.of("100.00"), Money.ZERO, LUIS, TO, NOW));
    }

    @Test
    void aOtroBancoCobraLaComisionDelServidorYElEventoNoTraeReceptor() {
        when(references.next()).thenReturn("GB00000001");
        when(accounts.moveFunds(ANA, FROM, new Target.OtherBank(), Money.of("10.00"), Money.of("0.25")))
                .thenReturn(moved(null));

        Transfer result = useCase.execute(command(TransferMode.OTROS, "  Banco Ejemplo 0012345 ", "10.00"));

        assertThat(result.destination()).isEqualTo("Banco Ejemplo 0012345");
        assertThat(result.fee()).isEqualTo(Money.of("0.25"));
        assertThat(result.total()).isEqualTo(Money.of("10.25"));
        verify(events).publish(new TransferCompleted(TRANSFER_ID, ANA, FROM, "Banco Ejemplo 0012345",
                Money.of("10.00"), Money.of("0.25"), null, null, NOW));
    }

    @Test
    void entreCuentasPropiasElReceptorEsElMismoCliente() {
        when(references.next()).thenReturn("GB00000002");
        when(accounts.moveFunds(ANA, FROM, new Target.OwnAccount(TO), Money.of("5.00"), Money.ZERO))
                .thenReturn(moved(new Credited(ANA, TO, "2222", "Cuenta corriente")));

        useCase.execute(command(TransferMode.PROPIAS, TO.toString(), "5.00"));

        verify(events).publish(new TransferCompleted(TRANSFER_ID, ANA, FROM, "Cuenta corriente •••• 2222",
                Money.of("5.00"), Money.ZERO, ANA, TO, NOW));
    }

    @Test
    void elEventoSePublicaSoloDespuesDeGuardarElComprobante() {
        when(references.next()).thenReturn("GB00000004");
        when(accounts.moveFunds(any(), any(), any(), any(), any())).thenReturn(moved(null));

        useCase.execute(command(TransferMode.OTROS, "Banco Ejemplo", "1"));

        var orden = inOrder(transfers, events);
        orden.verify(transfers).save(any());
        orden.verify(events).publish(any(TransferCompleted.class));
    }

    @Test
    void siLaReferenciaYaExisteGeneraOtra() {
        when(references.next()).thenReturn("GB11111111", "GB22222222");
        when(transfers.existsByReference("GB11111111")).thenReturn(true);
        when(accounts.moveFunds(any(), any(), any(), any(), any())).thenReturn(moved(null));

        assertThat(useCase.execute(command(TransferMode.OTROS, "Banco Ejemplo", "1")).reference())
                .isEqualTo("GB22222222");
    }

    @Test
    void siNoLograReferenciaUnicaFallaSinAsentarNada() {
        when(references.next()).thenReturn("GB11111111");
        when(transfers.existsByReference(any())).thenReturn(true);
        when(accounts.moveFunds(any(), any(), any(), any(), any())).thenReturn(moved(null));

        assertThatThrownBy(() -> useCase.execute(command(TransferMode.OTROS, "Banco Ejemplo", "1")))
                .isInstanceOf(IllegalStateException.class);
        verify(transfers, never()).save(any());
        verifyNoInteractions(events);
    }

    @Test
    void siLasCuentasRechazanElMovimientoNoSeAsientaNiSeGuardaNada() {
        BusinessRuleException sinSaldo = new BusinessRuleException("SALDO_INSUFICIENTE", "no alcanza");
        when(accounts.moveFunds(any(), any(), any(), any(), any())).thenThrow(sinSaldo);

        assertThatThrownBy(() -> useCase.execute(command(TransferMode.OTROS, "Banco Ejemplo", "999")))
                .isSameAs(sinSaldo);
        verify(transfers, never()).save(any());
        verifyNoInteractions(events);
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
        verifyNoInteractions(accounts, events, transfers);
    }

    @Test
    void laComisionLaPonePorElModoNuncaElCliente() {
        when(references.next()).thenReturn("GB00000003");
        when(accounts.moveFunds(eq(ANA), eq(FROM), any(), any(), any())).thenReturn(moved(null));
        ArgumentCaptor<Money> fee = ArgumentCaptor.forClass(Money.class);

        useCase.execute(command(TransferMode.OTROS, "Banco Ejemplo", "1"));

        verify(accounts).moveFunds(eq(ANA), eq(FROM), any(), any(), fee.capture());
        assertThat(fee.getValue()).isEqualTo(TransferMode.OTROS.fee());
    }

    // ---- límites ----------------------------------------------------------------------------------------------

    @Test
    void unaTransferenciaAOtroBancoQueSuperaElMaximoPorOperacionSeRechazaSinMoverNada() {
        assertThatThrownBy(() -> useCase.execute(command(TransferMode.OTROS, "Banco Ejemplo", "5000.01")))
                .isInstanceOfSatisfying(BusinessRuleException.class, e -> {
                    assertThat(e.code()).isEqualTo("LIMITE_POR_TRANSFERENCIA");
                    assertThat(e.getMessage()).contains("5000.00");
                });
        verifyNoInteractions(accounts, events);
        verify(transfers, never()).save(any());
    }

    @Test
    void justoEnElMaximoPorOperacionSiPasa() {
        when(references.next()).thenReturn("GB00000010");
        when(accounts.moveFunds(any(), any(), any(), any(), any())).thenReturn(moved(null));

        assertThat(useCase.execute(command(TransferMode.TERCEROS, "4444444444", "5000.00")).amount())
                .isEqualTo(Money.of("5000.00"));
    }

    @Test
    void siConEstaTransferenciaSeSuperaElLimiteDiarioSeRechazaYDiceCuantoLeQueda() {
        when(transfers.sentOutsideOwnAccounts(eq(ANA), any(), any())).thenReturn(Money.of("9000.00"));

        assertThatThrownBy(() -> useCase.execute(command(TransferMode.TERCEROS, "4444444444", "1000.01")))
                .isInstanceOfSatisfying(BusinessRuleException.class, e -> {
                    assertThat(e.code()).isEqualTo("LIMITE_DIARIO");
                    assertThat(e.getMessage()).contains("1000.00");
                });
        verifyNoInteractions(accounts, events);
    }

    @Test
    void conTodoElCupoDelDiaUsadoLeQuedaCeroYNuncaUnNumeroNegativo() {
        when(transfers.sentOutsideOwnAccounts(eq(ANA), any(), any())).thenReturn(Money.of("12000.00")); // p. ej. si se bajó el límite

        assertThatThrownBy(() -> useCase.execute(command(TransferMode.OTROS, "Banco Ejemplo", "1")))
                .isInstanceOfSatisfying(BusinessRuleException.class, e -> {
                    assertThat(e.code()).isEqualTo("LIMITE_DIARIO");
                    assertThat(e.getMessage()).contains("puedes enviar 0").doesNotContain("-");
                });
    }

    @Test
    void loQueJustoCompletaElCupoDelDiaSiPasa() {
        when(references.next()).thenReturn("GB00000011");
        when(transfers.sentOutsideOwnAccounts(eq(ANA), any(), any())).thenReturn(Money.of("9000.00"));
        when(accounts.moveFunds(any(), any(), any(), any(), any())).thenReturn(moved(null));

        assertThat(useCase.execute(command(TransferMode.OTROS, "Banco Ejemplo", "1000.00")).amount())
                .isEqualTo(Money.of("1000.00"));
    }

    @Test
    void entreCuentasPropiasNoHayLimiteNiSeConsultaElHistorial() {
        when(references.next()).thenReturn("GB00000012");
        when(accounts.moveFunds(any(), any(), any(), any(), any()))
                .thenReturn(moved(new Credited(ANA, TO, "2222", "Cuenta corriente")));

        useCase.execute(command(TransferMode.PROPIAS, TO.toString(), "999999.00"));

        verify(transfers, never()).sentOutsideOwnAccounts(any(), any(), any());
    }

    @Test
    void elDiaSeCuentaEnLaZonaDelBancoNoEnLaDelServidor() {
        // NOW = 2026-12-06T15:42Z = 10:42 en Panamá (UTC-5): el día va de las 05:00Z a las 05:00Z del siguiente.
        when(references.next()).thenReturn("GB00000013");
        when(accounts.moveFunds(any(), any(), any(), any(), any())).thenReturn(moved(null));

        useCase.execute(command(TransferMode.OTROS, "Banco Ejemplo", "1"));

        verify(transfers).sentOutsideOwnAccounts(ANA, Instant.parse("2026-12-06T05:00:00Z"),
                Instant.parse("2026-12-07T05:00:00Z"));
    }

    @Test
    void dosEnviosSimultaneosDelMismoClienteNoPuedenPasarLosDosConElMismoCupo() throws Exception {
        TransferLimits pequenos = new TransferLimits(Money.of("600"), Money.of("1000"), ZoneId.of("America/Panama"));
        for (int ronda = 0; ronda < 30; ronda++) {
            var historial = new SumaDeTransferencias();
            var cuentas = mock(AccountsApi.class);
            when(cuentas.moveFunds(any(), any(), any(), any(), any())).thenReturn(moved(null));
            var references = new java.util.concurrent.atomic.AtomicInteger();
            var concurrente = new MakeTransferUseCase(cuentas, mock(EventPublisher.class), historial,
                    () -> "GB" + String.format("%08d", references.incrementAndGet()), () -> UUID.randomUUID(),
                    Clock.fixed(NOW, ZoneOffset.UTC), pequenos);
            var salida = new java.util.concurrent.CountDownLatch(1);
            var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
            try {
                var resultados = new java.util.ArrayList<java.util.concurrent.Future<Boolean>>();
                for (int i = 0; i < 2; i++) {
                    resultados.add(pool.submit(() -> {
                        salida.await();
                        try {
                            concurrente.execute(command(TransferMode.OTROS, "Banco Ejemplo", "600"));
                            return true;
                        } catch (BusinessRuleException e) {
                            return false;
                        }
                    }));
                }
                salida.countDown();
                long pasaron = 0;
                for (var r : resultados) {
                    pasaron += r.get() ? 1 : 0;
                }
                assertThat(pasaron).as("ronda " + ronda).isEqualTo(1); // 600 + 600 > 1000
            } finally {
                pool.shutdownNow();
            }
        }
    }

    /** Historial de mentira que de verdad suma lo guardado, para probar la carrera por el cupo diario. */
    private static final class SumaDeTransferencias implements TransferRepository {

        private final java.util.List<Transfer> guardadas = new java.util.concurrent.CopyOnWriteArrayList<>();

        @Override
        public void save(Transfer transfer) {
            guardadas.add(transfer);
        }

        @Override
        public boolean existsByReference(String reference) {
            return guardadas.stream().anyMatch(t -> t.reference().equals(reference));
        }

        @Override
        public Money sentOutsideOwnAccounts(UUID ownerId, Instant from, Instant to) {
            return guardadas.stream().filter(t -> t.ownerId().equals(ownerId)).map(Transfer::amount)
                    .reduce(Money.ZERO, Money::plus);
        }
    }
}
