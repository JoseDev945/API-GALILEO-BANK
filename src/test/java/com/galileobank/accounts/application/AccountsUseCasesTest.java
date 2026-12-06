package com.galileobank.accounts.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.galileobank.accounts.domain.Account;
import com.galileobank.accounts.domain.AccountType;
import com.galileobank.shared.domain.IdGenerator;
import com.galileobank.shared.domain.Money;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AccountsUseCasesTest {

    private static final Instant NOW = Instant.parse("2026-12-04T20:00:00Z");
    private static final UUID OWNER = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b");
    private static final UUID ACCOUNT_ID = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-000000000001");

    @Mock AccountRepository accounts;
    @Mock AccountNumberGenerator numbers;
    @Mock IdGenerator ids;

    private OpenSavingsAccountUseCase open;

    @BeforeEach
    void preparar() {
        open = new OpenSavingsAccountUseCase(accounts, numbers, ids, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void abreLaCuentaDeAhorrosConSaldoCero() {
        when(accounts.existsByOwnerAndType(OWNER, AccountType.AHORROS)).thenReturn(false);
        when(numbers.next()).thenReturn("1234564821");
        when(accounts.existsByNumber("1234564821")).thenReturn(false);
        when(ids.next()).thenReturn(ACCOUNT_ID);

        open.execute(OWNER);

        ArgumentCaptor<Account> guardada = ArgumentCaptor.forClass(Account.class);
        verify(accounts).save(guardada.capture());
        assertThat(guardada.getValue().ownerId()).isEqualTo(OWNER);
        assertThat(guardada.getValue().type()).isEqualTo(AccountType.AHORROS);
        assertThat(guardada.getValue().balance()).isEqualTo(Money.ZERO);
        assertThat(guardada.getValue().openedAt()).isEqualTo(NOW);
    }

    @Test
    void esIdempotenteSiYaTieneCuentaDeAhorros() {
        when(accounts.existsByOwnerAndType(OWNER, AccountType.AHORROS)).thenReturn(true);

        open.execute(OWNER);

        verify(accounts, never()).save(any());
    }

    @Test
    void siElNumeroYaExisteGeneraOtro() {
        when(accounts.existsByOwnerAndType(OWNER, AccountType.AHORROS)).thenReturn(false);
        when(numbers.next()).thenReturn("1111111111", "2222222222");
        when(accounts.existsByNumber("1111111111")).thenReturn(true);
        when(accounts.existsByNumber("2222222222")).thenReturn(false);
        when(ids.next()).thenReturn(ACCOUNT_ID);

        open.execute(OWNER);

        ArgumentCaptor<Account> guardada = ArgumentCaptor.forClass(Account.class);
        verify(accounts).save(guardada.capture());
        assertThat(guardada.getValue().number()).isEqualTo("2222222222");
    }

    @Test
    void siNoLograUnNumeroUnicoFallaSinGuardarNada() {
        when(accounts.existsByOwnerAndType(OWNER, AccountType.AHORROS)).thenReturn(false);
        when(numbers.next()).thenReturn("1111111111");
        when(accounts.existsByNumber("1111111111")).thenReturn(true);

        assertThatThrownBy(() -> open.execute(OWNER)).isInstanceOf(IllegalStateException.class);

        verify(accounts, never()).save(any());
    }

    @Test
    void listaSoloLosProductosDelClienteIndicado() {
        Account suya = Account.open(ACCOUNT_ID, OWNER, AccountType.AHORROS, "1234564821", NOW);
        when(accounts.findByOwner(OWNER)).thenReturn(List.of(suya));

        assertThat(new ListAccountsUseCase(accounts).execute(OWNER)).containsExactly(suya);
    }
}
