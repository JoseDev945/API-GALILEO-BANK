package com.galileobank.movements.application;

import com.galileobank.movements.domain.Movement;
import com.galileobank.movements.domain.MovementFilter;
import java.util.List;
import java.util.UUID;

/** Caso de uso: los movimientos del cliente para la pantalla de movimientos. */
public class ListMovementsUseCase {

    private final MovementRepository movements;

    public ListMovementsUseCase(MovementRepository movements) {
        this.movements = movements;
    }

    /**
     * Solo devuelve movimientos del cliente indicado: el id sale del token, nunca de la petición.
     *
     * @param accountId opcional: limita a una cuenta
     * @param filter    opcional: sin él se devuelven todos
     */
    public List<Movement> execute(UUID ownerId, UUID accountId, MovementFilter filter) {
        MovementFilter effective = filter == null ? MovementFilter.TODOS : filter;
        return movements.findByOwner(ownerId, accountId).stream().filter(effective::accepts).toList();
    }
}
