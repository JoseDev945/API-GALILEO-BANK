package com.galileobank.movements.application;

import com.galileobank.movements.domain.Movement;
import com.galileobank.shared.domain.IdGenerator;
import com.galileobank.shared.domain.Money;
import java.time.Clock;
import java.util.UUID;

/**
 * Caso de uso: asentar un movimiento en el estado de cuenta.
 *
 * <p>Es la puerta de entrada para los demás módulos (transferencias, pagos, tarjetas…): ellos deciden
 * <i>qué</i> pasó y este módulo solo lo registra con la hora del servidor, nunca la que mande un cliente.
 */
public class RecordMovementUseCase {

    private final MovementRepository movements;
    private final IdGenerator ids;
    private final Clock clock;

    public RecordMovementUseCase(MovementRepository movements, IdGenerator ids, Clock clock) {
        this.movements = movements;
        this.ids = ids;
        this.clock = clock;
    }

    public Movement execute(UUID ownerId, UUID accountId, String title, String category, Money amount) {
        Movement movement = new Movement(ids.next(), ownerId, accountId, title, category, amount, clock.instant());
        movements.save(movement);
        return movement;
    }
}
