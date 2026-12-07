package com.galileobank.accounts.application;

import com.galileobank.accounts.domain.Account;
import com.galileobank.accounts.domain.AccountErrors;
import com.galileobank.shared.domain.Money;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Caso de uso: mueve dinero desde una cuenta de depósito del cliente hacia otra cuenta (propia o de un
 * tercero) o hacia otro banco. Es la <b>puerta de entrada que usan los demás módulos</b> (transferencias,
 * pagos) para tocar saldos: ellos deciden la comisión y el concepto; este módulo protege el saldo.
 *
 * <p>Primero se debita el origen (con la comprobación de saldo dentro de la operación atómica) y solo
 * después se acredita el destino, así que nunca se acredita dinero que no se pudo debitar.
 */
public class MoveFundsUseCase {

    /** A dónde va el dinero. */
    public sealed interface Target {

        /** Otra cuenta del mismo cliente, por su id. */
        record OwnAccount(UUID accountId) implements Target {
        }

        /** Cuenta de otro cliente de Galileo BANK, por su número completo de 10 dígitos. */
        record AccountNumber(String number) implements Target {
        }

        /** Otro banco: el dinero sale de Galileo BANK y no se acredita a ninguna cuenta nuestra. */
        record OtherBank() implements Target {
        }
    }

    /** La cuenta que recibió el dinero; solo existe si el destino es de Galileo BANK. */
    public record Credited(UUID ownerId, UUID accountId, String last4, String name) {
    }

    /** Resultado del movimiento de fondos. {@code credited} es nulo si el dinero salió a otro banco. */
    public record Result(
            UUID fromAccountId, String fromLast4, String fromName, Money fromBalance, Credited credited) {
    }

    private final AccountRepository accounts;

    public MoveFundsUseCase(AccountRepository accounts) {
        this.accounts = accounts;
    }

    /**
     * @param amount lo que recibe el destino (mayor que cero)
     * @param fee    comisión que paga el cliente además del monto (cero o más)
     */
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
