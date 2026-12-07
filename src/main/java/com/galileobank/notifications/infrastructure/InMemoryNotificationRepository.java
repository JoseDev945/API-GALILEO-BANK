package com.galileobank.notifications.infrastructure;

import com.galileobank.notifications.application.NotificationRepository;
import com.galileobank.notifications.domain.Notification;
import com.galileobank.notifications.domain.NotificationErrors;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.UnaryOperator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/** Adaptador <b>en memoria</b> solo para desarrollo y pruebas (se pierde al reiniciar). El de SQL Server llega aparte. */
@Repository
@ConditionalOnProperty(name = "galileo.persistence", havingValue = "memory", matchIfMissing = true)
class InMemoryNotificationRepository implements NotificationRepository {

    /** Una notificación con su orden de llegada (los UUIDv7 no ordenan dentro del mismo milisegundo). */
    private record Entry(long sequence, Notification notification) {
    }

    private final Map<UUID, Entry> notifications = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    @Override
    public void save(Notification notification) {
        notifications.compute(notification.id(), (id, previous) ->
                new Entry(previous == null ? sequence.incrementAndGet() : previous.sequence(), notification));
    }

    @Override
    public List<Notification> findByOwner(UUID ownerId) {
        return notifications.values().stream()
                .filter(e -> e.notification().ownerId().equals(ownerId))
                .sorted(Comparator.comparing((Entry e) -> e.notification().createdAt())
                        .thenComparingLong(Entry::sequence).reversed())
                .map(Entry::notification)
                .toList();
    }

    @Override
    public Optional<Notification> findById(UUID id) {
        return Optional.ofNullable(notifications.get(id)).map(Entry::notification);
    }

    @Override
    public Notification update(UUID id, UnaryOperator<Notification> change) {
        // compute es atómico por clave: si change lanza, el valor anterior se conserva.
        Entry updated = notifications.computeIfPresent(id,
                (key, current) -> new Entry(current.sequence(), change.apply(current.notification())));
        if (updated == null) {
            throw NotificationErrors.notFound();
        }
        return updated.notification();
    }

    @Override
    public int markAllRead(UUID ownerId) {
        AtomicInteger marked = new AtomicInteger();
        notifications.replaceAll((id, entry) -> {
            if (!entry.notification().ownerId().equals(ownerId) || entry.notification().read()) {
                return entry;
            }
            marked.incrementAndGet();
            return new Entry(entry.sequence(), entry.notification().markRead());
        });
        return marked.get();
    }
}
