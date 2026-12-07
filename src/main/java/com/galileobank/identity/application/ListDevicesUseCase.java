package com.galileobank.identity.application;

import com.galileobank.identity.domain.Session;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Caso de uso: los dispositivos con sesión abierta del cliente (pantalla «Seguridad»). */
public class ListDevicesUseCase {

    /** Una sesión y si es la del dispositivo que hace la consulta. */
    public record DeviceView(Session session, boolean current) {
    }

    private final SessionRepository sessions;
    private final Clock clock;

    public ListDevicesUseCase(SessionRepository sessions, Clock clock) {
        this.sessions = sessions;
        this.clock = clock;
    }

    /** La del dispositivo actual va primero; el resto, de la más reciente a la más antigua. */
    public List<DeviceView> execute(UUID userId, UUID currentSessionId) {
        Instant now = clock.instant();
        return sessions.findByUser(userId).stream()
                .filter(s -> !s.isExpiredAt(now))
                .map(s -> new DeviceView(s, s.id().equals(currentSessionId)))
                .sorted(Comparator.comparing(DeviceView::current).reversed()
                        .thenComparing(v -> v.session().lastSeenAt(), Comparator.reverseOrder()))
                .toList();
    }
}
