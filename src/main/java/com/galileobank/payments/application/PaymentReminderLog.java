package com.galileobank.payments.application;

import java.util.UUID;

/**
 * Puerto de salida: recuerda a qué pagos ya se les avisó, para que el recordatorio sea de una sola vez aunque el
 * proceso corra cada hora (o en varias instancias a la vez).
 */
public interface PaymentReminderLog {

    /**
     * Reclama el aviso de un pago en una sola operación atómica: solo quien lo reclama primero lo envía.
     *
     * @return {@code true} si este llamador debe avisar; {@code false} si ya se avisó
     */
    boolean claim(UUID paymentId);

    /** Devuelve el aviso reclamado si no se pudo enviar, para reintentarlo en la próxima corrida. */
    void release(UUID paymentId);
}
