package com.galileobank.notifications.application;

import java.util.UUID;

/** Caso de uso: marcar como leídas todas las notificaciones del cliente. Es idempotente. */
public class MarkAllNotificationsReadUseCase {

    private final NotificationRepository notifications;

    public MarkAllNotificationsReadUseCase(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    /** @return cuántas estaban sin leer */
    public int execute(UUID ownerId) {
        return notifications.markAllRead(ownerId);
    }
}
