package com.galileobank.movements.application;

import com.galileobank.movements.domain.Movement;
import com.galileobank.movements.events.MovementRecorded;
import com.galileobank.shared.domain.EventPublisher;
import com.galileobank.shared.domain.IdGenerator;
import com.galileobank.shared.domain.Money;
import java.time.Clock;
import java.util.UUID;

/**
 * Caso de uso: asentar un movimiento en el estado de cuenta.
 *
 * <p>Es la puerta de entrada para los demás módulos (transferencias, pagos, tarjetas…): ellos deciden
 * <i>qué</i> pasó y este módulo solo lo registra con la hora del servidor, nunca la que mande un cliente.
 * Al asentarlo publica {@link MovementRecorded} para que otros módulos (notificaciones) reaccionen.
 */
public class RecordMovementUseCase {

    private final MovementRepository movements;
    private final IdGenerator ids;
    private final EventPublisher events;
    private final Clock clock;

    public RecordMovementUseCase(MovementRepository movements, IdGenerator ids, EventPublisher events, Clock clock) {
        this.movements = movements;
        this.ids = ids;
        this.events = events;
        this.clock = clock;
    }

    public Movement execute(UUID ownerId, UUID accountId, String title, String category, Money amount) {
        Movement movement = new Movement(ids.next(), ownerId, accountId, title, category, amount, clock.instant());
        movements.save(movement);
        // Se avisa solo cuando el movimiento ya quedó guardado.
        events.publish(new MovementRecorded(movement.id(), ownerId, accountId, movement.title(),
                movement.amount().amount(), movement.occurredAt()));
        return movement;
    }
}
