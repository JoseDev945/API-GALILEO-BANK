package com.galileobank.transfers.domain;

import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.Money;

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

    /** La transferencia supera el máximo permitido por operación. */
    public static BusinessRuleException perTransferLimit(Money limit) {
        return new BusinessRuleException("LIMITE_POR_TRANSFERENCIA",
                "El monto máximo por transferencia es " + limit + ".");
    }

    /** Con esta transferencia se superaría lo que el cliente puede enviar hoy; {@code remaining} es lo que aún le queda. */
    public static BusinessRuleException dailyLimit(Money remaining) {
        return new BusinessRuleException("LIMITE_DIARIO",
                "Superas tu límite diario de transferencias. Hoy aún puedes enviar " + remaining + ".");
    }
}
