package com.galileobank.cards.domain;

import java.util.Locale;

/** Débito (descuenta de la cuenta) o crédito (usa una línea con límite). */
public enum CardType {
    DEBITO,
    CREDITO;

    public String code() {
        return name().toLowerCase(Locale.ROOT);
    }
}
