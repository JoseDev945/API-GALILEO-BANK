package com.galileobank.identity.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Una sesión abierta de un cliente en un dispositivo. Su id viaja en el token (claim {@code sid}) y es lo que
 * permite cerrarla: sin sesión registrada, el token deja de valer aunque no haya vencido.
 *
 * @param deviceName nombre para mostrar, tomado de un vocabulario fijo (nunca el texto crudo del navegador)
 * @param mobile     si es un teléfono (ícono del front)
 * @param expiresAt  cuándo vence el token de esta sesión
 */
public record Session(
        UUID id, UUID userId, String deviceName, boolean mobile, Instant createdAt, Instant lastSeenAt,
        Instant expiresAt) {

    public Session {
        Objects.requireNonNull(id, "El id no puede ser nulo");
        Objects.requireNonNull(userId, "El cliente no puede ser nulo");
        Objects.requireNonNull(deviceName, "El dispositivo no puede ser nulo");
        Objects.requireNonNull(createdAt, "La fecha de creación no puede ser nula");
        Objects.requireNonNull(lastSeenAt, "La última actividad no puede ser nula");
        Objects.requireNonNull(expiresAt, "El vencimiento no puede ser nulo");
    }

    public static Session open(UUID id, UUID userId, DeviceInfo device, Instant now, Instant expiresAt) {
        return new Session(id, userId, device.name(), device.mobile(), now, now, expiresAt);
    }

    public Session seenAt(Instant when) {
        return new Session(id, userId, deviceName, mobile, createdAt, when, expiresAt);
    }

    public boolean isExpiredAt(Instant now) {
        return !now.isBefore(expiresAt);
    }
}
