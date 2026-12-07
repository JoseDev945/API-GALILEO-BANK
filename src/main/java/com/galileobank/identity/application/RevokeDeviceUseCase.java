package com.galileobank.identity.application;

import com.galileobank.identity.domain.IdentityErrors;
import java.util.UUID;

/**
 * Caso de uso: cerrar la sesión de otro dispositivo. El token de ese dispositivo deja de valer de inmediato.
 * La sesión del propio dispositivo se cierra con {@link LogoutUseCase}.
 */
public class RevokeDeviceUseCase {

    private final SessionRepository sessions;

    public RevokeDeviceUseCase(SessionRepository sessions) {
        this.sessions = sessions;
    }

    /** Un dispositivo ajeno responde igual que uno inexistente ({@code DISPOSITIVO_NO_ENCONTRADO}). */
    public void execute(UUID userId, UUID currentSessionId, UUID deviceId) {
        if (deviceId.equals(currentSessionId)) {
            throw IdentityErrors.currentDevice();
        }
        if (sessions.removeByIdAndUser(deviceId, userId).isEmpty()) {
            throw IdentityErrors.deviceNotFound();
        }
    }
}
