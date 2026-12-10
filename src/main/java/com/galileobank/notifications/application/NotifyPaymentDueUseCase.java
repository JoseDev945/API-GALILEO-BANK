package com.galileobank.notifications.application;

import com.galileobank.notifications.domain.Notification;
import com.galileobank.notifications.domain.NotificationType;
import com.galileobank.shared.domain.IdGenerator;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Caso de uso: avisa al cliente de que un pago programado vence pronto (o ya venció sin pagarse).
 *
 * <p>Si el cliente apagó la categoría «pagos» no se crea nada.
 */
public class NotifyPaymentDueUseCase {

    /** @param daysUntilDue 0 es hoy, 1 mañana, negativo es que ya venció */
    public record Command(UUID ownerId, String title, BigDecimal amount, int daysUntilDue, Instant occurredAt) {
    }

    private final NotificationRepository notifications;
    private final NotificationPrefsRepository prefs;
    private final IdGenerator ids;

    public NotifyPaymentDueUseCase(NotificationRepository notifications, NotificationPrefsRepository prefs, IdGenerator ids) {
        this.notifications = notifications;
        this.prefs = prefs;
        this.ids = ids;
    }

    public void execute(Command command) {
        if (!prefs.get(command.ownerId()).allows(NotificationType.PAGO)) {
            return;
        }
        boolean overdue = command.daysUntilDue() < 0;
        notifications.save(Notification.unread(ids.next(), command.ownerId(), NotificationType.PAGO,
                overdue ? "Pago vencido" : "Pago por vencer",
                command.title() + " · $" + NotifyMovementUseCase.format(command.amount()) + " · "
                        + when(command.daysUntilDue()),
                command.occurredAt()));
    }

    private static String when(int days) {
        return switch (days) {
            case 0 -> "vence hoy";
            case 1 -> "vence mañana";
            case -1 -> "venció ayer";
            default -> days > 1 ? "vence en " + days + " días" : "venció hace " + -days + " días";
        };
    }
}
