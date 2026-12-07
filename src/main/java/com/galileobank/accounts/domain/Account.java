package com.galileobank.accounts.domain;

import com.galileobank.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;

/**
 * Producto financiero de un cliente.
 *
 * @param number  número completo de 10 dígitos; es un dato sensible y nunca sale de la API: el cliente
 *                solo ve los últimos 4 dígitos
 * @param balance saldo; en una tarjeta de crédito, el crédito disponible
 */
public record Account(UUID id, UUID ownerId, AccountType type, String number, Money balance, Instant openedAt) {

    private static final int NUMBER_LENGTH = 10;

    public Account {
        if (number == null || !number.matches("\\d{" + NUMBER_LENGTH + "}")) {
            throw new IllegalArgumentException("El número de cuenta debe tener " + NUMBER_LENGTH + " dígitos");
        }
    }

    /** Abre un producto nuevo con saldo cero. */
    public static Account open(UUID id, UUID ownerId, AccountType type, String number, Instant now) {
        return new Account(id, ownerId, type, number, Money.ZERO, now);
    }

    /** Cuentas que guardan dinero del cliente (no la línea de crédito de una tarjeta). */
    public boolean isDeposit() {
        return !type.isCredit();
    }

    /**
     * Resta dinero. Falla con {@code SALDO_INSUFICIENTE} si no alcanza: el saldo nunca queda negativo.
     * Solo las cuentas de depósito se debitan; el crédito de una tarjeta se maneja en su propio flujo.
     */
    public Account debit(Money amount) {
        requireDepositAndPositive(amount);
        if (!balance.isGreaterThanOrEqualTo(amount)) {
            throw AccountErrors.insufficientFunds();
        }
        return withBalance(balance.minus(amount));
    }

    public Account credit(Money amount) {
        requireDepositAndPositive(amount);
        return withBalance(balance.plus(amount));
    }

    private void requireDepositAndPositive(Money amount) {
        if (!isDeposit()) {
            throw new IllegalStateException("Solo las cuentas de depósito se debitan o acreditan");
        }
        if (amount == null || !amount.isPositive()) {
            throw new IllegalArgumentException("El monto debe ser mayor que cero");
        }
    }

    private Account withBalance(Money newBalance) {
        return new Account(id, ownerId, type, number, newBalance, openedAt);
    }

    public String last4() {
        return number.substring(number.length() - 4);
    }

    @Override
    public String toString() {
        return "Account[id=" + id + ", type=" + type + ", last4=" + last4() + "]"; // nunca el número completo
    }
}
