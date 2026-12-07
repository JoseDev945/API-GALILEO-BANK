package com.galileobank.notifications.application;

import com.galileobank.notifications.domain.Notification;
import com.galileobank.notifications.domain.NotificationType;
import com.galileobank.shared.domain.IdGenerator;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

/**
 * Caso de uso: avisa al cliente de un movimiento nuevo en su cuenta.
 *
 * <p>Si el cliente apagó la categoría «movimientos» no se crea nada.
 */
public class NotifyMovementUseCase {

    /** Datos del movimiento que importan para el aviso. */
    public record Command(UUID ownerId, String title, BigDecimal amount, Instant occurredAt) {
    }

    private static final String MINUS = "−"; // el signo menos tipográfico, igual que en el front

    private final NotificationRepository notifications;
    private final NotificationPrefsRepository prefs;
    private final IdGenerator ids;

    public NotifyMovementUseCase(NotificationRepository notifications, NotificationPrefsRepository prefs, IdGenerator ids) {
        this.notifications = notifications;
        this.prefs = prefs;
        this.ids = ids;
    }

    public void execute(Command command) {
        if (!prefs.get(command.ownerId()).allows(NotificationType.MOVIMIENTO)) {
            return;
        }
        boolean income = command.amount().signum() > 0;
        notifications.save(Notification.unread(ids.next(), command.ownerId(), NotificationType.MOVIMIENTO,
                income ? "Dinero recibido" : "Cargo en tu cuenta",
                command.title() + " · " + (income ? "+" : MINUS) + "$" + format(command.amount().abs()),
                command.occurredAt()));
    }

    /** {@code 1250} -> {@code 1,250.00}, como lo muestra el front. */
    private static String format(BigDecimal amount) {
        return new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US)).format(amount);
    }
}
