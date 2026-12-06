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

    public String last4() {
        return number.substring(number.length() - 4);
    }

    @Override
    public String toString() {
        return "Account[id=" + id + ", type=" + type + ", last4=" + last4() + "]"; // nunca el número completo
    }
}
