package com.galileobank.accounts.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.galileobank.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AccountTest {

    private static final Instant NOW = Instant.parse("2026-12-04T20:00:00Z");

    private static Account account(String number) {
        return Account.open(UUID.randomUUID(), UUID.randomUUID(), AccountType.AHORROS, number, NOW);
    }

    @Test
    void unaCuentaNuevaNaceConSaldoCeroYMuestraSoloLosUltimos4Digitos() {
        Account account = account("1234564821");

        assertThat(account.balance()).isEqualTo(Money.ZERO);
        assertThat(account.openedAt()).isEqualTo(NOW);
        assertThat(account.last4()).isEqualTo("4821");
    }

    @Test
    void elToStringNuncaIncluyeElNumeroCompleto() {
        assertThat(account("1234564821").toString()).contains("4821").doesNotContain("123456");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "123", "12345678901", "abcdefghij", "12345 6789"})
    void rechazaNumerosQueNoSonDe10Digitos(String number) {
        assertThatThrownBy(() -> account(number)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rechazaUnNumeroNulo() {
        assertThatThrownBy(() -> account(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void soloLaTarjetaEsDeCredito() {
        assertThat(AccountType.TARJETA.isCredit()).isTrue();
        assertThat(AccountType.AHORROS.isCredit()).isFalse();
        assertThat(AccountType.CORRIENTE.isCredit()).isFalse();
        assertThat(AccountType.AHORROS.displayName()).isEqualTo("Cuenta de ahorros");
    }
}
