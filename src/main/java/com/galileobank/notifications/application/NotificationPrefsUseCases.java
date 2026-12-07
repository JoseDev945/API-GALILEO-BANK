package com.galileobank.notifications.application;

import com.galileobank.notifications.domain.NotificationPrefs;
import com.galileobank.notifications.domain.PrefsChange;
import java.util.UUID;

/** Casos de uso de las preferencias: consultarlas y cambiarlas. */
public class NotificationPrefsUseCases {

    private final NotificationPrefsRepository prefs;

    public NotificationPrefsUseCases(NotificationPrefsRepository prefs) {
        this.prefs = prefs;
    }

    public NotificationPrefs get(UUID ownerId) {
        return prefs.get(ownerId);
    }

    /** Cambia solo lo enviado; lo demás queda como estaba. */
    public NotificationPrefs update(UUID ownerId, PrefsChange change) {
        return prefs.update(ownerId, current -> current.with(change));
    }
}
