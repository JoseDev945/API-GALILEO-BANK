package com.galileobank.accounts.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.galileobank.accounts.domain.Account;
import com.galileobank.accounts.domain.AccountType;
import com.galileobank.accounts.events.FundsDeposited;
import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.EventPublisher;
import com.galileobank.shared.domain.Money;
import com.galileobank.shared.domain.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DepositFundsUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-10T15:00:00Z");
    private static final UUID ANA = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000a");

    private final FakeAccounts accounts = new FakeAccounts();
    private final EventPublisher events = mock(EventPublisher.class);
    private final DepositFundsUseCase useCase =
            new DepositFundsUseCase(accounts, events, Clock.fixed(NOW, ZoneOffset.UTC));

    private final Account ahorros = accounts.add(ANA, AccountType.AHORROS, "1111111111", "10.00");
    private final Account tarjeta = accounts.add(ANA, AccountType.TARJETA, "3333333333", "2800.00");

    @Test
    void acreditaElSaldoYAvisaConElConceptoDelCanal() {
        useCase.execute(ahorros.id(), Money.of("250.50"), "  Depósito en ventanilla ");

        assertThat(accounts.findById(ahorros.id()).orElseThrow().balance()).isEqualTo(Money.of("260.50"));
        verify(events).publish(new FundsDeposited(
                ahorros.id(), ANA, "Depósito en ventanilla", Money.of("250.50"), NOW));
    }

    @Test
    void sinConceptoSeMuestraComoDeposito() {
        useCase.execute(ahorros.id(), Money.of("1"), null);
        useCase.execute(ahorros.id(), Money.of("1"), "   ");

        verify(events, org.mockito.Mockito.times(2)).publish(
                new FundsDeposited(ahorros.id(), ANA, "Depósito", Money.of("1"), NOW));
    }

    @Test
    void unMontoNoPositivoSeRechazaSinTocarNada() {
        for (Money invalido : new Money[] {null, Money.ZERO, Money.of("-5")}) {
            assertThatThrownBy(() -> useCase.execute(ahorros.id(), invalido, "x"))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        assertThat(accounts.findById(ahorros.id()).orElseThrow().balance()).isEqualTo(Money.of("10.00"));
        verifyNoInteractions(events);
    }

    @Test
    void laLineaDeCreditoDeUnaTarjetaNoRecibeDepositos() {
        assertThatThrownBy(() -> useCase.execute(tarjeta.id(), Money.of("5"), "x"))
                .isInstanceOfSatisfying(BusinessRuleException.class,
                        e -> assertThat(e.code()).isEqualTo("CUENTA_DEPOSITO_INVALIDA"));
        assertThat(accounts.findById(tarjeta.id()).orElseThrow().balance()).isEqualTo(Money.of("2800.00"));
        verifyNoInteractions(events);
    }

    @Test
    void unaCuentaQueNoExisteDaCuentaNoEncontradaYNoAvisa() {
        assertThatThrownBy(() -> useCase.execute(UUID.randomUUID(), Money.of("5"), "x"))
                .isInstanceOfSatisfying(NotFoundException.class,
                        e -> assertThat(e.code()).isEqualTo("CUENTA_NO_ENCONTRADA"));
        verifyNoInteractions(events);
    }
}
