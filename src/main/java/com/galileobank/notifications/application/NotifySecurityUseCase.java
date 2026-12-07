package com.galileobank.notifications.application;

import com.galileobank.notifications.domain.Notification;
import com.galileobank.notifications.domain.NotificationType;
import com.galileobank.shared.domain.IdGenerator;
import java.time.Instant;
import java.util.UUID;

/**
 * Caso de uso: avisa al cliente de un hecho de seguridad en su cuenta (hoy, el cambio de contraseña).
 *
 * <p>Si el cliente apagó la categoría «seguridad» no se crea nada.
 */
public class NotifySecurityUseCase {

    /** Datos del hecho que importan para el aviso. */
    public record Command(UUID ownerId, String title, String detail, Instant occurredAt) {
    }

    private final NotificationRepository notifications;
    private final NotificationPrefsRepository prefs;
    private final IdGenerator ids;

    public NotifySecurityUseCase(NotificationRepository notifications, NotificationPrefsRepository prefs, IdGenerator ids) {
        this.notifications = notifications;
        this.prefs = prefs;
        this.ids = ids;
    }

    public void execute(Command command) {
        if (!prefs.get(command.ownerId()).allows(NotificationType.SEGURIDAD)) {
            return;
        }
        notifications.save(Notification.unread(ids.next(), command.ownerId(), NotificationType.SEGURIDAD,
                command.title(), command.detail(), command.occurredAt()));
    }
}
