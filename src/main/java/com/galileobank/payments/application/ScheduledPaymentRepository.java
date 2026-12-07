package com.galileobank.payments.application;

import com.galileobank.payments.domain.ScheduledPayment;
import java.util.List;
import java.util.UUID;

/** Puerto de salida: cómo el módulo guarda y consulta los pagos programados. */
public interface ScheduledPaymentRepository {

    void save(ScheduledPayment payment);

    /** Pagos del cliente, del que vence primero al que vence después; a igual fecha, en el orden en que se programaron. */
    List<ScheduledPayment> findByOwner(UUID ownerId);

    /**
     * Borra el pago solo si es del cliente, en una sola operación atómica.
     *
     * @return {@code true} si existía y era suyo
     */
    boolean deleteByIdAndOwner(UUID id, UUID ownerId);
}
