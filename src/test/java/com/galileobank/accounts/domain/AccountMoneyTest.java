package com.galileobank.accounts.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccountMoneyTest {

    private static final Instant NOW = Instant.parse("2026-12-04T20:00:00Z");

    private static Account account(AccountType type, String balance) {
        return new Account(UUID.randomUUID(), UUID.randomUUID(), type, "1234564821", Money.of(balance), NOW);
    }

    @Test
    void acreditarYDebitarDevuelvenUnaCuentaNuevaSinTocarLaOriginal() {
        Account original = account(AccountType.AHORROS, "100.00");

        Account conMas = original.credit(Money.of("50.25"));
        Account conMenos = original.debit(Money.of("30.10"));

        assertThat(conMas.balance()).isEqualTo(Money.of("150.25"));
        assertThat(conMenos.balance()).isEqualTo(Money.of("69.90"));
        assertThat(original.balance()).isEqualTo(Money.of("100.00"));
        assertThat(conMas.id()).isEqualTo(original.id());
        assertThat(conMas.number()).isEqualTo(original.number());
    }

    @Test
    void sePuedeDebitarTodoElSaldoPeroNoUnCentavoMas() {
        Account account = account(AccountType.CORRIENTE, "10.00");

        assertThat(account.debit(Money.of("10.00")).balance()).isEqualTo(Money.ZERO);
        assertThatThrownBy(() -> account.debit(Money.of("10.01")))
                .isInstanceOfSatisfying(BusinessRuleException.class,
                        e -> assertThat(e.code()).isEqualTo("SALDO_INSUFICIENTE"));
    }

    @Test
    void rechazaMontosQueNoSonPositivos() {
        Account account = account(AccountType.AHORROS, "100.00");

        assertThatThrownBy(() -> account.debit(Money.ZERO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> account.credit(Money.of("-1"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> account.credit(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void unaTarjetaDeCreditoNoSeDebitaNiSeAcreditaPorAqui() {
        Account tarjeta = account(AccountType.TARJETA, "2800.00");

        assertThat(tarjeta.isDeposit()).isFalse();
        assertThat(account(AccountType.AHORROS, "0").isDeposit()).isTrue();
        assertThatThrownBy(() -> tarjeta.debit(Money.of("1"))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> tarjeta.credit(Money.of("1"))).isInstanceOf(IllegalStateException.class);
    }
}
