package com.galileobank.accounts.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.galileobank.accounts.domain.Account;
import com.galileobank.accounts.domain.AccountType;
import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.Money;
import com.galileobank.shared.domain.NotFoundException;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class InMemoryAccountRepositoryUpdateTest {

    private static final Instant NOW = Instant.parse("2026-12-04T20:00:00Z");
    private final InMemoryAccountRepository repository = new InMemoryAccountRepository();

    private Account guardar(String number, String balance) {
        Account account = new Account(UUID.randomUUID(), UUID.randomUUID(), AccountType.AHORROS, number,
                Money.of(balance), NOW);
        repository.save(account);
        return account;
    }

    @Test
    void buscaPorIdYPorNumero() {
        Account account = guardar("1111111111", "5");

        assertThat(repository.findById(account.id())).contains(account);
        assertThat(repository.findByNumber("1111111111")).contains(account);
        assertThat(repository.findById(UUID.randomUUID())).isEmpty();
        assertThat(repository.findByNumber("9999999999")).isEmpty();
    }

    @Test
    void updateGuardaYDevuelveLaCuentaCambiada() {
        Account account = guardar("1111111111", "100");

        Account updated = repository.update(account.id(), a -> a.credit(Money.of("25")));

        assertThat(updated.balance()).isEqualTo(Money.of("125"));
        assertThat(repository.findById(account.id()).orElseThrow().balance()).isEqualTo(Money.of("125"));
    }

    @Test
    void siElCambioFallaLaCuentaQuedaIntactaYLaExcepcionSePropaga() {
        Account account = guardar("1111111111", "10");

        assertThatThrownBy(() -> repository.update(account.id(), a -> a.debit(Money.of("11"))))
                .isInstanceOf(BusinessRuleException.class);

        assertThat(repository.findById(account.id()).orElseThrow().balance()).isEqualTo(Money.of("10"));
    }

    @Test
    void actualizarUnaCuentaInexistenteEsNotFound() {
        assertThatThrownBy(() -> repository.update(UUID.randomUUID(), a -> a))
                .isInstanceOfSatisfying(NotFoundException.class,
                        e -> assertThat(e.code()).isEqualTo("CUENTA_NO_ENCONTRADA"));
    }

    @Test
    void cienDebitosSimultaneosNuncaGastanMasDelSaldo() throws Exception {
        // Saldo de 10 y 100 hilos que intentan debitar 1: solo 10 pueden pasar, y el saldo queda en cero.
        Account account = guardar("1111111111", "10");
        int hilos = 100;
        AtomicInteger aceptados = new AtomicInteger();
        AtomicInteger rechazados = new AtomicInteger();
        CountDownLatch salida = new CountDownLatch(1);

        try (var pool = Executors.newFixedThreadPool(hilos)) {
            for (int i = 0; i < hilos; i++) {
                pool.submit(() -> {
                    salida.await();
                    try {
                        repository.update(account.id(), a -> a.debit(Money.of("1")));
                        aceptados.incrementAndGet();
                    } catch (BusinessRuleException e) {
                        rechazados.incrementAndGet();
                    }
                    return null;
                });
            }
            salida.countDown();
        } // close() espera a que terminen todos los hilos

        assertThat(aceptados.get()).isEqualTo(10);
        assertThat(rechazados.get()).isEqualTo(hilos - 10);
        assertThat(repository.findById(account.id()).orElseThrow().balance()).isEqualTo(Money.ZERO);
    }
}
