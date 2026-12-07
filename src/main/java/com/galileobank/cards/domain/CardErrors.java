package com.galileobank.cards.domain;

import com.galileobank.shared.domain.NotFoundException;

/** Catálogo de errores del módulo de tarjetas. */
public final class CardErrors {

    private CardErrors() {
    }

    /** Mismo error si la tarjeta no existe o es de otro cliente: no revela qué tarjetas existen. */
    public static NotFoundException notFound() {
        return new NotFoundException("TARJETA_NO_ENCONTRADA", "No encontramos esa tarjeta.");
    }
}
