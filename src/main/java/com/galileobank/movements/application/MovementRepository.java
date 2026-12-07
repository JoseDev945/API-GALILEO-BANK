package com.galileobank.movements.application;

import com.galileobank.movements.domain.Movement;
import java.util.List;
import java.util.UUID;

/** Puerto de salida: cómo el módulo guarda y consulta movimientos. */
public interface MovementRepository {

    void save(Movement movement);

    /**
     * Movimientos del cliente, del más reciente al más antiguo; los del mismo instante, el último asentado
     * primero (el orden de llegada debe ser estable: no se puede desempatar por id, que es aleatorio). Con {@code accountId} solo los de esa
     * cuenta; si la cuenta no es del cliente simplemente no hay coincidencias (no se revela si existe).
     */
    List<Movement> findByOwner(UUID ownerId, UUID accountId);
}
