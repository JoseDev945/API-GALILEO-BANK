package com.galileobank.payments.domain;

import java.util.Objects;

/**
 * Categoría de servicio que se puede pagar (electricidad, agua…).
 *
 * @param id   identificador estable (p. ej. {@code electricidad}); el cliente lo manda al programar un pago
 * @param icon nombre del ícono del front ({@code bolt}, {@code drop}…); la API solo lo transporta
 */
public record PaymentCategory(String id, String name, String icon) {

    public PaymentCategory {
        Objects.requireNonNull(id, "El id no puede ser nulo");
        Objects.requireNonNull(name, "El nombre no puede ser nulo");
        Objects.requireNonNull(icon, "El ícono no puede ser nulo");
    }
}
