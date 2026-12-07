package com.galileobank.movements.domain;

import com.galileobank.shared.domain.Money;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Un movimiento del estado de cuenta: una compra, un depósito, una transferencia…
 *
 * <p>El movimiento es un registro histórico: una vez creado no se edita. El monto lleva signo (negativo =
 * gasto, positivo = ingreso), igual que en el front; un movimiento de monto cero no tiene sentido y se rechaza.
 *
 * @param ownerId   cliente dueño; el módulo filtra siempre por este id (sale del token, nunca de la petición)
 * @param accountId producto al que afecta; es una referencia por id, este módulo no conoce las clases de cuentas
 * @param category  etiqueta que muestra la app: Débito, Servicios, Ingreso, Transferencia, Efectivo…
 */
public record Movement(
        UUID id, UUID ownerId, UUID accountId, String title, String category, Money amount, Instant occurredAt) {

    public Movement {
        Objects.requireNonNull(id, "El id no puede ser nulo");
        Objects.requireNonNull(ownerId, "El cliente no puede ser nulo");
        Objects.requireNonNull(accountId, "La cuenta no puede ser nula");
        Objects.requireNonNull(amount, "El monto no puede ser nulo");
        Objects.requireNonNull(occurredAt, "La fecha no puede ser nula");
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("El título del movimiento no puede estar vacío");
        }
        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException("La categoría del movimiento no puede estar vacía");
        }
        if (amount.isZero()) {
            throw new IllegalArgumentException("Un movimiento no puede ser de monto cero");
        }
        title = title.strip();
        category = category.strip();
    }

    public boolean isIncome() {
        return amount.isPositive();
    }

    public boolean isExpense() {
        return amount.isNegative();
    }
}
