package com.galileobank.notifications.infrastructure;

import com.galileobank.movements.events.MovementRecorded;
import com.galileobank.notifications.application.NotifyMovementUseCase;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Reacciona al evento de movimientos: avisa al cliente. Solo conoce el evento público, no sus clases internas. */
@Component
class MovementRecordedListener {

    private final NotifyMovementUseCase notifyMovement;

    MovementRecordedListener(NotifyMovementUseCase notifyMovement) {
        this.notifyMovement = notifyMovement;
    }

    @EventListener
    void on(MovementRecorded event) {
        notifyMovement.execute(new NotifyMovementUseCase.Command(
                event.ownerId(), event.title(), event.amount(), event.occurredAt()));
    }
}
