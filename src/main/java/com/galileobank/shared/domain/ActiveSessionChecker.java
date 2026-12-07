package com.galileobank.shared.domain;

import java.util.UUID;

/**
 * Puerto que la seguridad de la API usa para saber si la sesión de un token sigue abierta.
 *
 * <p>Un JWT firmado y sin vencer no basta: si el cliente cerró esa sesión (o la cerró desde otro dispositivo) el
 * token debe dejar de valer aunque aún no haya vencido. La implementación la da el módulo de identidad, dueño de las
 * sesiones; así {@code shared} no conoce sus clases.
 */
public interface ActiveSessionChecker {

    /** @return {@code true} si esa sesión existe, es de ese cliente y no ha vencido ni se revocó */
    boolean isActive(UUID sessionId, UUID userId);
}
