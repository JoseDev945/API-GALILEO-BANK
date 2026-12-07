package com.galileobank.notifications.domain;

import java.util.Locale;

/** Categoría de una notificación; coincide con las categorías que el cliente puede activar o apagar. */
public enum NotificationType {
    MOVIMIENTO,
    PAGO,
    SEGURIDAD,
    PROMO;

    public String code() {
        return name().toLowerCase(Locale.ROOT);
    }
}
