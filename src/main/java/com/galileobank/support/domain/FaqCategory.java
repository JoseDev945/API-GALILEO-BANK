package com.galileobank.support.domain;

/** Categorías de las preguntas frecuentes, con el texto que muestra la app. */
public enum FaqCategory {
    CUENTA("Cuenta"),
    TRANSFERENCIAS("Transferencias"),
    TARJETAS("Tarjetas"),
    SEGURIDAD("Seguridad");

    private final String label;

    FaqCategory(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
