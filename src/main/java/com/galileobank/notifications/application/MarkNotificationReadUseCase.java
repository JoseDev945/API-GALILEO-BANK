package com.galileobank.notifications.application;

import com.galileobank.notifications.domain.Notification;
import com.galileobank.notifications.domain.NotificationErrors;
import java.util.UUID;

/** Caso de uso: marcar una notificación como leída. Es idempotente. */
public class MarkNotificationReadUseCase {

    private final NotificationRepository notifications;

    public MarkNotificationReadUseCase(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    /** Una notificación ajena responde igual que una inexistente. */
    public Notification execute(UUID ownerId, UUID notificationId) {
        notifications.findById(notificationId)
                .filter(n -> n.ownerId().equals(ownerId))
                .orElseThrow(NotificationErrors::notFound);
        return notifications.update(notificationId, Notification::markRead);
    }
}
