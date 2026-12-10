package com.galileobank.movements.application;

import com.galileobank.shared.domain.Money;
import java.util.UUID;

/** Caso de uso: asienta en el estado de cuenta el gasto de un pago de servicio ya cobrado. */
public class RecordPaymentMovementUseCase {

    private static final String CATEGORY_SERVICES = "Servicios";

    /**
     * @param title  nombre del servicio pagado
     * @param amount lo que se pagó (mayor que cero)
     */
    public record Command(UUID ownerId, UUID fromAccountId, String title, Money amount) {
    }

    private final RecordMovementUseCase recordMovement;

    public RecordPaymentMovementUseCase(RecordMovementUseCase recordMovement) {
        this.recordMovement = recordMovement;
    }

    public void execute(Command command) {
        recordMovement.execute(command.ownerId(), command.fromAccountId(), "Pago de " + command.title(),
                CATEGORY_SERVICES, command.amount().negate());
    }
}
