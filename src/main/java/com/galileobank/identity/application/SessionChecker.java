package com.galileobank.identity.application;

import com.galileobank.shared.domain.ActiveSessionChecker;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Comprueba en cada petición que la sesión del token siga abierta y, de paso, anota su actividad (para «Activo
 * ahora» en la lista de dispositivos). La actividad se anota como mucho una vez por minuto para no escribir en cada
 * petición.
 */
public class SessionChecker implements ActiveSessionChecker {

    private static final Duration TOUCH_EVERY = Duration.ofMinutes(1);

    private final SessionRepository sessions;
    private final Clock clock;

    public SessionChecker(SessionRepository sessions, Clock clock) {
        this.sessions = sessions;
        this.clock = clock;
    }

    @Override
    public boolean isActive(UUID sessionId, UUID userId) {
        Instant now = clock.instant();
        return sessions.findById(sessionId)
                .filter(s -> s.userId().equals(userId) && !s.isExpiredAt(now))
                .map(s -> {
                    if (Duration.between(s.lastSeenAt(), now).compareTo(TOUCH_EVERY) >= 0) {
                        sessions.touch(s.id(), now);
                    }
                    return true;
                })
                .orElse(false);
    }
}
