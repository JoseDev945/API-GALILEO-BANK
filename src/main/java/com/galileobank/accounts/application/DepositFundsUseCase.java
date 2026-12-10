package com.galileobank.accounts.application;

import com.galileobank.accounts.domain.AccountErrors;
import com.galileobank.accounts.events.FundsDeposited;
import com.galileobank.shared.domain.EventPublisher;
import com.galileobank.shared.domain.Money;
import java.time.Clock;
import java.util.UUID;

/**
 * Caso de uso: acredita dinero que llegó de fuera del banco a una cuenta de depósito.
 *
 * <p>No hay endpoint público que lo llame: acuñar saldo no puede estar al alcance de un cliente. Lo usan canales
 * internos (ventanilla, red interbancaria, la semilla de desarrollo) a través de {@code AccountsApi}. El crédito es
 * atómico ({@code AccountRepository.update}) y el aviso se publica solo cuando el saldo ya cambió.
 */
public class DepositFundsUseCase {

    private static final String DEFAULT_CONCEPT = "Depósito";

    private final AccountRepository accounts;
    private final EventPublisher events;
    private final Clock clock;

    public DepositFundsUseCase(AccountRepository accounts, EventPublisher events, Clock clock) {
        this.accounts = accounts;
        this.events = events;
        this.clock = clock;
    }

    public void execute(UUID accountId, Money amount, String concept) {
        if (amount == null || !amount.isPositive()) {
            throw new IllegalArgumentException("El monto debe ser mayor que cero");
        }
        var credited = accounts.update(accountId, account -> {
            if (!account.isDeposit()) {
                throw AccountErrors.invalidDepositAccount();
            }
            return account.credit(amount);
        });
        String shown = concept == null || concept.isBlank() ? DEFAULT_CONCEPT : concept.strip();
        events.publish(new FundsDeposited(credited.id(), credited.ownerId(), shown, amount, clock.instant()));
    }
}
