package com.galileobank.identity.infrastructure;

import com.galileobank.identity.application.SessionRepository;
import com.galileobank.identity.domain.Session;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/** Adaptador <b>en memoria</b> solo para desarrollo y pruebas (se pierde al reiniciar). El de SQL Server llega aparte. */
@Repository
@ConditionalOnProperty(name = "galileo.persistence", havingValue = "memory", matchIfMissing = true)
class InMemorySessionRepository implements SessionRepository {

    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

    @Override
    public void save(Session session) {
        sessions.put(session.id(), session);
    }

    @Override
    public Optional<Session> findById(UUID id) {
        return Optional.ofNullable(sessions.get(id));
    }

    @Override
    public List<Session> findByUser(UUID userId) {
        return sessions.values().stream().filter(s -> s.userId().equals(userId)).toList();
    }

    @Override
    public Optional<Session> removeByIdAndUser(UUID id, UUID userId) {
        AtomicReference<Session> removed = new AtomicReference<>();
        // computeIfPresent es atómico por clave: comprobar el dueño y cerrar no admiten un paso intermedio.
        sessions.computeIfPresent(id, (key, current) -> {
            if (current.userId().equals(userId)) {
                removed.set(current);
                return null;
            }
            return current;
        });
        return Optional.ofNullable(removed.get());
    }

    @Override
    public int removeAllExcept(UUID userId, UUID keepId) {
        int closed = 0;
        for (Session session : findByUser(userId)) {
            if (!session.id().equals(keepId) && removeByIdAndUser(session.id(), userId).isPresent()) {
                closed++;
            }
        }
        return closed;
    }

    @Override
    public void touch(UUID id, Instant when) {
        sessions.computeIfPresent(id, (key, current) -> current.seenAt(when));
    }

    @Override
    public void prune(UUID userId, Instant now, int maxActive) {
        findByUser(userId).stream().filter(s -> s.isExpiredAt(now))
                .forEach(s -> removeByIdAndUser(s.id(), userId));
        List<Session> alive = findByUser(userId).stream()
                .sorted(Comparator.comparing(Session::lastSeenAt).reversed()).toList();
        alive.stream().skip(maxActive).forEach(s -> removeByIdAndUser(s.id(), userId));
    }
}
