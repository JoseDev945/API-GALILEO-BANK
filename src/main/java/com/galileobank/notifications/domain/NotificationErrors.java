package com.galileobank.notifications.domain;

import com.galileobank.shared.domain.NotFoundException;

/** Catálogo de errores del módulo de notificaciones. */
public final class NotificationErrors {

    private NotificationErrors() {
    }

    /** Mismo error si la notificación no existe o es de otro cliente: no revela qué ids existen. */
    public static NotFoundException notFound() {
        return new NotFoundException("NOTIFICACION_NO_ENCONTRADA", "No encontramos esa notificación.");
    }
}
