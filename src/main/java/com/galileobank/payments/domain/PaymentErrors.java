package com.galileobank.payments.domain;

import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.NotFoundException;

/** Catálogo de errores del módulo de pagos de servicios. */
public final class PaymentErrors {

    private PaymentErrors() {
    }

    public static BusinessRuleException invalidCategory() {
        return new BusinessRuleException("CATEGORIA_NO_VALIDA", "Esa categoría de pago no existe.");
    }

    public static BusinessRuleException invalidDueDate() {
        return new BusinessRuleException("FECHA_VENCIMIENTO_INVALIDA",
                "El vencimiento debe ser desde hoy y dentro del próximo año.");
    }

    public static BusinessRuleException limitReached(int limit) {
        return new BusinessRuleException("LIMITE_PAGOS_PROGRAMADOS",
                "Tienes el máximo de " + limit + " pagos programados. Cancela alguno para agregar otro.");
    }

    /** Mismo error si el pago no existe o es de otro cliente: no revela qué pagos existen. */
    public static NotFoundException notFound() {
        return new NotFoundException("PAGO_NO_ENCONTRADO", "No encontramos ese pago.");
    }
}
