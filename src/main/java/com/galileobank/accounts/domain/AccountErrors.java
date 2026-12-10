package com.galileobank.accounts.domain;

import com.galileobank.shared.domain.BusinessRuleException;

/** Catálogo de errores del módulo de cuentas: códigos estables que recibe el front. */
public final class AccountErrors {

    private AccountErrors() {
    }

    public static BusinessRuleException insufficientFunds() {
        return new BusinessRuleException("SALDO_INSUFICIENTE", "El monto supera tu saldo disponible.");
    }

    /**
     * Mismo error si la cuenta de origen no existe, es de otro cliente o es una tarjeta: no revela
     * qué cuentas existen.
     */
    public static BusinessRuleException invalidOrigin() {
        return new BusinessRuleException("CUENTA_ORIGEN_INVALIDA", "Elige una de tus cuentas de depósito como origen.");
    }

    /** Solo las cuentas de depósito reciben dinero de fuera; la línea de crédito de una tarjeta no. */
    public static BusinessRuleException invalidDepositAccount() {
        return new BusinessRuleException("CUENTA_DEPOSITO_INVALIDA", "Esa cuenta no admite depósitos.");
    }

    /** Mismo error para destino inexistente, ajeno-no-permitido, tarjeta o igual al origen. */
    public static BusinessRuleException invalidDestination() {
        return new BusinessRuleException("DESTINO_NO_VALIDO", "No pudimos validar la cuenta de destino.");
    }
}
