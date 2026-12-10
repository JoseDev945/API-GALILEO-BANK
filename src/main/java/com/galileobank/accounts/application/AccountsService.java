package com.galileobank.accounts.application;

import com.galileobank.accounts.api.AccountsApi;
import com.galileobank.shared.domain.Money;
import java.util.UUID;

/**
 * Implementación de la API publicada de cuentas: reparte cada operación en su caso de uso. Los demás módulos solo
 * ven {@link AccountsApi}; los casos de uso siguen siendo privados.
 */
public class AccountsService implements AccountsApi {

    private final MoveFundsUseCase moveFunds;
    private final DepositFundsUseCase depositFunds;

    public AccountsService(MoveFundsUseCase moveFunds, DepositFundsUseCase depositFunds) {
        this.moveFunds = moveFunds;
        this.depositFunds = depositFunds;
    }

    @Override
    public Result moveFunds(UUID ownerId, UUID fromAccountId, Target target, Money amount, Money fee) {
        return moveFunds.execute(ownerId, fromAccountId, target, amount, fee);
    }

    @Override
    public void deposit(UUID accountId, Money amount, String concept) {
        depositFunds.execute(accountId, amount, concept);
    }
}
