package com.galileobank.notifications.application;

import com.galileobank.notifications.domain.NotificationPrefs;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** Puerto de salida: preferencias de notificación por cliente. */
public interface NotificationPrefsRepository {

    /** Las del cliente, o las predeterminadas si nunca las tocó. */
    NotificationPrefs get(UUID ownerId);

    /**
     * Cambia las preferencias de forma <b>atómica</b> (partiendo de las predeterminadas si no había): dos PATCH
     * simultáneos de interruptores distintos no se pisan.
     */
    NotificationPrefs update(UUID ownerId, UnaryOperator<NotificationPrefs> change);
}
