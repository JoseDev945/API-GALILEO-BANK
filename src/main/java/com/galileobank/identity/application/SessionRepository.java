package com.galileobank.identity.application;

import com.galileobank.identity.domain.Session;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: cómo el módulo guarda las sesiones abiertas de los clientes. */
public interface SessionRepository {

    void save(Session session);

    Optional<Session> findById(UUID id);

    /** Sesiones del cliente, en cualquier orden. */
    List<Session> findByUser(UUID userId);

    /**
     * Cierra la sesión solo si es del cliente, en una sola operación atómica.
     *
     * @return la sesión cerrada, o vacío si no existía o era de otro cliente
     */
    Optional<Session> removeByIdAndUser(UUID id, UUID userId);

    /** Cierra todas las sesiones del cliente salvo {@code keepId}; devuelve cuántas cerró. */
    int removeAllExcept(UUID userId, UUID keepId);

    /** Anota actividad; no hace nada si la sesión ya no existe (nunca la «resucita»). */
    void touch(UUID id, Instant when);

    /**
     * Limpia las sesiones del cliente: quita las vencidas y, si quedan más de {@code maxActive}, las de actividad
     * más antigua. Así una cuenta no acumula sesiones sin fin.
     */
    void prune(UUID userId, Instant now, int maxActive);
}
