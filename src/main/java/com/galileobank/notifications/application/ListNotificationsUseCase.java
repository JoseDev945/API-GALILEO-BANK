package com.galileobank.notifications.application;

import com.galileobank.notifications.domain.Notification;
import java.util.List;
import java.util.UUID;

/** Caso de uso: la bandeja de notificaciones del cliente. */
public class ListNotificationsUseCase {

    private final NotificationRepository notifications;

    public ListNotificationsUseCase(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    /** Solo devuelve las del cliente indicado: el id sale del token, nunca de la petición. */
    public List<Notification> execute(UUID ownerId) {
        return notifications.findByOwner(ownerId);
    }
}
