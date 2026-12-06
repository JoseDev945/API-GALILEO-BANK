package com.galileobank.accounts.domain;

/** Tipo de producto que se muestra en la pantalla de inicio. */
public enum AccountType {
    AHORROS("Cuenta de ahorros"),
    CORRIENTE("Cuenta corriente"),
    TARJETA("Tarjeta de crédito");

    private final String displayName;

    AccountType(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    /**
     * En una tarjeta de crédito el monto es el crédito <i>disponible</i>, no dinero del cliente:
     * por eso la app lo rotula "Disponible" y no se suma al saldo total.
     */
    public boolean isCredit() {
        return this == TARJETA;
    }
}
