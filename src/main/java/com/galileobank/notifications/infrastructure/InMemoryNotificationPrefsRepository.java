package com.galileobank.notifications.infrastructure;

import com.galileobank.notifications.application.NotificationPrefsRepository;
import com.galileobank.notifications.domain.NotificationPrefs;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/** Adaptador <b>en memoria</b> solo para desarrollo y pruebas (se pierde al reiniciar). El de SQL Server llega aparte. */
@Repository
@ConditionalOnProperty(name = "galileo.persistence", havingValue = "memory", matchIfMissing = true)
class InMemoryNotificationPrefsRepository implements NotificationPrefsRepository {

    private final Map<UUID, NotificationPrefs> prefs = new ConcurrentHashMap<>();

    @Override
    public NotificationPrefs get(UUID ownerId) {
        return prefs.getOrDefault(ownerId, NotificationPrefs.defaults());
    }

    @Override
    public NotificationPrefs update(UUID ownerId, UnaryOperator<NotificationPrefs> change) {
        return prefs.compute(ownerId, (id, current) -> change.apply(current == null ? NotificationPrefs.defaults() : current));
    }
}
