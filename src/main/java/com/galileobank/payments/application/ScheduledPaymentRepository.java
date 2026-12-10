package com.galileobank.payments.application;

import com.galileobank.payments.domain.ScheduledPayment;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: cómo el módulo guarda y consulta los pagos programados. */
public interface ScheduledPaymentRepository {

    void save(ScheduledPayment payment);

    /** Pagos del cliente, del que vence primero al que vence después; a igual fecha, en el orden en que se programaron. */
    List<ScheduledPayment> findByOwner(UUID ownerId);

    /** Pagos de todos los clientes que vencen hasta {@code lastDay} inclusive (los ya vencidos también), por fecha. */
    List<ScheduledPayment> findDueUntil(LocalDate lastDay);

    /**
     * Quita el pago solo si es del cliente, en una sola operación atómica, y lo devuelve. Quien lo quita primero
     * «lo reclama»: si dos peticiones simultáneas intentan cobrarlo o cancelarlo, solo una recibe el pago.
     *
     * @return el pago quitado, o vacío si no existía o era de otro cliente
     */
    Optional<ScheduledPayment> removeByIdAndOwner(UUID id, UUID ownerId);
}
