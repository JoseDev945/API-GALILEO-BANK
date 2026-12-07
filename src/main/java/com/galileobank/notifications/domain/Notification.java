package com.galileobank.notifications.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Un aviso en la bandeja del cliente. Es un registro histórico: lo único que cambia es que se marca como leído.
 *
 * @param detail texto ya compuesto para mostrar; puede incluir montos, pero nunca números de cuenta o tarjeta
 */
public record Notification(
        UUID id, UUID ownerId, NotificationType type, String title, String detail, Instant createdAt, boolean read) {

    public Notification {
        Objects.requireNonNull(id, "El id no puede ser nulo");
        Objects.requireNonNull(ownerId, "El cliente no puede ser nulo");
        Objects.requireNonNull(type, "El tipo no puede ser nulo");
        Objects.requireNonNull(createdAt, "La fecha no puede ser nula");
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("El título de la notificación no puede estar vacío");
        }
        if (detail == null || detail.isBlank()) {
            throw new IllegalArgumentException("El detalle de la notificación no puede estar vacío");
        }
        title = title.strip();
        detail = detail.strip();
    }

    /** Una notificación nueva siempre nace sin leer. */
    public static Notification unread(
            UUID id, UUID ownerId, NotificationType type, String title, String detail, Instant createdAt) {
        return new Notification(id, ownerId, type, title, detail, createdAt, false);
    }

    public Notification markRead() {
        return read ? this : new Notification(id, ownerId, type, title, detail, createdAt, true);
    }
}
