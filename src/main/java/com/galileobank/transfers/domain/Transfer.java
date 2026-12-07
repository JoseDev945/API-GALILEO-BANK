package com.galileobank.transfers.domain;

import com.galileobank.shared.domain.Money;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Una transferencia ya ejecutada: registro histórico, nunca se edita.
 *
 * @param destination texto para mostrar al cliente (cuenta enmascarada o el destino del otro banco); el número
 *                    completo de una cuenta de tercero no se guarda aquí
 * @param amount      lo que recibe el destino
 * @param fee         lo que cobra el banco además del monto
 * @param reference   código que el cliente ve en el comprobante, p. ej. {@code GB48210397}
 */
public record Transfer(
        UUID id, UUID ownerId, TransferMode mode, UUID fromAccountId, String destination,
        Money amount, Money fee, String concept, String reference, Instant occurredAt) {

    public Transfer {
        Objects.requireNonNull(id, "El id no puede ser nulo");
        Objects.requireNonNull(ownerId, "El cliente no puede ser nulo");
        Objects.requireNonNull(mode, "El modo no puede ser nulo");
        Objects.requireNonNull(fromAccountId, "La cuenta de origen no puede ser nula");
        Objects.requireNonNull(destination, "El destino no puede ser nulo");
        Objects.requireNonNull(amount, "El monto no puede ser nulo");
        Objects.requireNonNull(fee, "La comisión no puede ser nula");
        Objects.requireNonNull(reference, "La referencia no puede ser nula");
        Objects.requireNonNull(occurredAt, "La fecha no puede ser nula");
        if (!amount.isPositive()) {
            throw new IllegalArgumentException("El monto de la transferencia debe ser mayor que cero");
        }
        if (fee.isNegative()) {
            throw new IllegalArgumentException("La comisión no puede ser negativa");
        }
        concept = concept == null ? "" : concept.strip();
    }

    /** Lo que sale de la cuenta de origen: monto más comisión. */
    public Money total() {
        return amount.plus(fee);
    }
}
