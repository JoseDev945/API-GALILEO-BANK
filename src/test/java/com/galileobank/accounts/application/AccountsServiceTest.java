package com.galileobank.accounts.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.galileobank.accounts.api.AccountsApi;
import com.galileobank.accounts.domain.AccountType;
import com.galileobank.shared.domain.EventPublisher;
import com.galileobank.shared.domain.Money;
import java.time.Clock;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/** La API publicada reparte cada operación en su caso de uso; aquí se comprueba el cableado de punta a punta. */
class AccountsServiceTest {

    private static final UUID ANA = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000a");

    private final FakeAccounts accounts = new FakeAccounts();
    private final AccountsApi api = new AccountsService(
            new MoveFundsUseCase(accounts),
            new DepositFundsUseCase(accounts, Mockito.mock(EventPublisher.class), Clock.systemUTC()));

    @Test
    void despuesDeDepositarSePuedeMoverElDinero() {
        var origen = accounts.add(ANA, AccountType.AHORROS, "1111111111", "0.00");

        api.deposit(origen.id(), Money.of("100.00"), "Depósito en ventanilla");
        var result = api.moveFunds(ANA, origen.id(), new AccountsApi.Target.OtherBank(), Money.of("40.00"),
                Money.of("0.25"));

        assertThat(result.fromBalance()).isEqualTo(Money.of("59.75"));
        assertThat(result.credited()).isNull();
    }
}
