package com.galileobank.transfers.domain;

import com.galileobank.shared.domain.BusinessRuleException;

/** Catálogo de errores del módulo de transferencias. */
public final class TransferErrors {

    private TransferErrors() {
    }

    /**
     * Mismo código y mensaje que {@code accounts} usa para un destino inexistente o no permitido: el cliente
     * no puede distinguir "esa cuenta no existe" de "esa cuenta no puede recibir", así que no sirve para
     * adivinar números de cuenta.
     */
    public static BusinessRuleException invalidDestination() {
        return new BusinessRuleException("DESTINO_NO_VALIDO", "No pudimos validar la cuenta de destino.");
    }
}
