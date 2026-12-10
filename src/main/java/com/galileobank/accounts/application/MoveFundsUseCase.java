package com.galileobank.accounts.application;

import com.galileobank.accounts.api.AccountsApi.Credited;
import com.galileobank.accounts.api.AccountsApi.Result;
import com.galileobank.accounts.api.AccountsApi.Target;
import com.galileobank.accounts.domain.Account;
import com.galileobank.accounts.domain.AccountErrors;
import com.galileobank.shared.domain.Money;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Caso de uso: mueve dinero desde una cuenta de depósito del cliente hacia otra cuenta (propia o de un
 * tercero) o hacia otro banco. Es la <b>puerta de entrada que usan los demás módulos</b> (transferencias,
 * pagos) para tocar saldos a través de {@code AccountsApi}: ellos deciden la comisión y el concepto; este
 * módulo protege el saldo.
 *
 * <p>Primero se debita el origen (con la comprobación de saldo dentro de la operación atómica) y solo
 * después se acredita el destino, así que nunca se acredita dinero que no se pudo debitar.
 */
public class MoveFundsUseCase {

    private final AccountRepository accounts;

    public MoveFundsUseCase(AccountRepository accounts) {
        this.accounts = accounts;
    }

    public Result execute(UUID ownerId, UUID fromAccountId, Target target, Money amount, Money fee) {
        Objects.requireNonNull(target, "El destino no puede ser nulo");
        if (amount == null || !amount.isPositive() || fee == null || fee.isNegative()) {
            throw new IllegalArgumentException("El monto debe ser mayor que cero y la comisión no puede ser negativa");
        }
        Account origin = accounts.findById(fromAccountId)
                .filter(a -> a.ownerId().equals(ownerId) && a.isDeposit())
                .orElseThrow(AccountErrors::invalidOrigin);
        Optional<Account> destination = resolve(ownerId, origin, target);

        Account debited = accounts.update(origin.id(), a -> a.debit(amount.plus(fee)));
        Credited credited = destination
                .map(d -> accounts.update(d.id(), a -> a.credit(amount)))
                .map(d -> new Credited(d.ownerId(), d.id(), d.last4(), d.type().displayName()))
                .orElse(null);
        return new Result(debited.id(), debited.last4(), debited.type().displayName(), debited.balance(), credited);
    }

    /** Valida el destino. Todo destino inválido da el mismo error: no se revela qué cuentas existen. */
    private Optional<Account> resolve(UUID ownerId, Account origin, Target target) {
        return switch (target) {
            case Target.OtherBank other -> Optional.empty();
            case Target.OwnAccount own -> Optional.of(validDestination(origin, accounts.findById(own.accountId())
                    .filter(a -> a.ownerId().equals(ownerId))));
            case Target.AccountNumber third -> Optional.of(validDestination(origin,
                    accounts.findByNumber(third.number())));
        };
    }

    private static Account validDestination(Account origin, Optional<Account> candidate) {
        return candidate
                .filter(Account::isDeposit)
                .filter(a -> !a.id().equals(origin.id()))
                .orElseThrow(AccountErrors::invalidDestination);
    }
}
