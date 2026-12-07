package com.galileobank.movements.application;

import com.galileobank.movements.domain.Movement;
import java.util.List;
import java.util.UUID;

/** Puerto de salida: cómo el módulo guarda y consulta movimientos. */
public interface MovementRepository {

    void save(Movement movement);

    /**
     * Movimientos del cliente, del más reciente al más antiguo. Con {@code accountId} solo los de esa
     * cuenta; si la cuenta no es del cliente simplemente no hay coincidencias (no se revela si existe).
     */
    List<Movement> findByOwner(UUID ownerId, UUID accountId);
}
