package com.galileobank.notifications.application;

import com.galileobank.notifications.domain.Notification;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** Puerto de salida: cómo el módulo guarda y consulta notificaciones. */
public interface NotificationRepository {

    void save(Notification notification);

    /** Notificaciones del cliente, de la más reciente a la más antigua (a igual instante, la última guardada primero). */
    List<Notification> findByOwner(UUID ownerId);

    Optional<Notification> findById(UUID id);

    /** Cambia una notificación de forma atómica. Si no existe lanza {@code NOTIFICACION_NO_ENCONTRADA}. */
    Notification update(UUID id, UnaryOperator<Notification> change);

    /** Marca como leídas todas las del cliente; devuelve cuántas estaban sin leer. */
    int markAllRead(UUID ownerId);
}
