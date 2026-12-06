package com.galileobank.accounts.application;

import com.galileobank.accounts.domain.Account;
import com.galileobank.accounts.domain.AccountType;
import com.galileobank.shared.domain.IdGenerator;
import java.time.Clock;
import java.util.UUID;

/**
 * Caso de uso: abre la cuenta de ahorros de un cliente recién activado.
 *
 * <p>Es <b>idempotente</b>: si el evento llega dos veces (reintento, reinicio) no se abre una segunda cuenta.
 */
public class OpenSavingsAccountUseCase {

    /** Intentos para evitar un número ya usado (es casi imposible repetir, pero el número es único). */
    private static final int MAX_NUMBER_ATTEMPTS = 10;

    private final AccountRepository accounts;
    private final AccountNumberGenerator numbers;
    private final IdGenerator ids;
    private final Clock clock;

    public OpenSavingsAccountUseCase(
            AccountRepository accounts, AccountNumberGenerator numbers, IdGenerator ids, Clock clock) {
        this.accounts = accounts;
        this.numbers = numbers;
        this.ids = ids;
        this.clock = clock;
    }

    public void execute(UUID ownerId) {
        if (accounts.existsByOwnerAndType(ownerId, AccountType.AHORROS)) {
            return;
        }
        accounts.save(Account.open(ids.next(), ownerId, AccountType.AHORROS, uniqueNumber(), clock.instant()));
    }

    private String uniqueNumber() {
        for (int i = 0; i < MAX_NUMBER_ATTEMPTS; i++) {
            String candidate = numbers.next();
            if (!accounts.existsByNumber(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("No se pudo generar un número de cuenta único");
    }
}
