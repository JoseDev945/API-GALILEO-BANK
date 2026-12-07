package com.galileobank.identity.application;

import java.util.UUID;

/** Caso de uso: cerrar la sesión actual. Es idempotente: cerrar una sesión ya cerrada no falla. */
public class LogoutUseCase {

    private final SessionRepository sessions;

    public LogoutUseCase(SessionRepository sessions) {
        this.sessions = sessions;
    }

    public void execute(UUID userId, UUID sessionId) {
        sessions.removeByIdAndUser(sessionId, userId);
    }
}
