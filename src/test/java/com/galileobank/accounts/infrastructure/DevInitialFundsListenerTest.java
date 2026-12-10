package com.galileobank.accounts.infrastructure;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.galileobank.accounts.api.AccountsApi;
import com.galileobank.accounts.application.AccountRepository;
import com.galileobank.accounts.domain.Account;
import com.galileobank.accounts.domain.AccountType;
import com.galileobank.identity.events.UserActivated;
import com.galileobank.shared.domain.Money;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DevInitialFundsListenerTest {

    private static final Instant NOW = Instant.parse("2026-12-10T15:00:00Z");
    private static final UUID ANA = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-00000000000a");

    private final AccountRepository accounts = mock(AccountRepository.class);
    private final AccountsApi api = mock(AccountsApi.class);
    private final Account ahorros = Account.open(UUID.randomUUID(), ANA, AccountType.AHORROS, "1111111111", NOW);

    @Test
    void conSaldoConfiguradoDepositaEnLaCuentaDeAhorrosDelClienteActivado() {
        when(accounts.findByOwner(ANA)).thenReturn(List.of(ahorros));

        new DevInitialFundsListener(new DevFundsProperties(new BigDecimal("500")), accounts, api)
                .on(new UserActivated(ANA, NOW));

        verify(api).deposit(ahorros.id(), Money.of("500"), "Saldo inicial de prueba");
    }

    @Test
    void sinSaldoConfiguradoOConCeroNoDepositaNada() {
        for (BigDecimal valor : new BigDecimal[] {null, BigDecimal.ZERO, new BigDecimal("-1")}) {
            new DevInitialFundsListener(new DevFundsProperties(valor), accounts, api).on(new UserActivated(ANA, NOW));
        }

        verify(api, never()).deposit(any(), any(), any());
    }

    @Test
    void siElClienteNoTieneCuentaDeAhorrosNoHaceNada() {
        when(accounts.findByOwner(ANA)).thenReturn(List.of());

        new DevInitialFundsListener(new DevFundsProperties(new BigDecimal("500")), accounts, api)
                .on(new UserActivated(ANA, NOW));

        verify(api, never()).deposit(any(), any(), any());
    }

    @Test
    void elSaldoDePruebaCorreDespuesDeQueSeAbraLaCuenta() {
        org.assertj.core.api.Assertions.assertThat(DevInitialFundsListener.ORDER)
                .isGreaterThan(UserActivatedListener.ORDER);
    }
}
