package com.galileobank.payments.domain;

import com.galileobank.shared.domain.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Un pago que el cliente dejó programado para una fecha de vencimiento.
 *
 * @param title     nombre de la categoría tal como se mostró al programarlo («Electricidad»)
 * @param reference identificador del cliente ante el proveedor (contrato, NIS, teléfono…)
 * @param dueDate   día de vencimiento, en la fecha del banco (Panamá)
 */
public record ScheduledPayment(
        UUID id, UUID ownerId, String categoryId, String title, String reference, Money amount, LocalDate dueDate,
        Instant createdAt) {

    /** Largo máximo de la referencia: los contratos de servicios no pasan de unos 20 caracteres. */
    public static final int MAX_REFERENCE_LENGTH = 40;

    public ScheduledPayment {
        Objects.requireNonNull(id, "El id no puede ser nulo");
        Objects.requireNonNull(ownerId, "El cliente no puede ser nulo");
        Objects.requireNonNull(categoryId, "La categoría no puede ser nula");
        Objects.requireNonNull(title, "El título no puede ser nulo");
        Objects.requireNonNull(reference, "La referencia no puede ser nula");
        Objects.requireNonNull(amount, "El monto no puede ser nulo");
        Objects.requireNonNull(dueDate, "El vencimiento no puede ser nulo");
        Objects.requireNonNull(createdAt, "La fecha de creación no puede ser nula");
        reference = reference.strip();
        if (reference.isEmpty() || reference.length() > MAX_REFERENCE_LENGTH) {
            throw new IllegalArgumentException(
                    "La referencia debe tener entre 1 y " + MAX_REFERENCE_LENGTH + " caracteres");
        }
        if (!amount.isPositive()) {
            throw new IllegalArgumentException("El monto del pago debe ser mayor que cero");
        }
    }
}
