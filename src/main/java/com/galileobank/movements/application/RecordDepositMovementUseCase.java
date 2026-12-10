package com.galileobank.movements.application;

import com.galileobank.shared.domain.Money;
import java.util.UUID;

/** Caso de uso: asienta en el estado de cuenta el ingreso de un depósito. */
public class RecordDepositMovementUseCase {

    private static final String CATEGORY_INCOME = "Ingreso";

    /**
     * @param concept cómo se le muestra el depósito al cliente
     * @param amount  lo que entró (mayor que cero)
     */
    public record Command(UUID ownerId, UUID accountId, String concept, Money amount) {
    }

    private final RecordMovementUseCase recordMovement;

    public RecordDepositMovementUseCase(RecordMovementUseCase recordMovement) {
        this.recordMovement = recordMovement;
    }

    public void execute(Command command) {
        recordMovement.execute(command.ownerId(), command.accountId(), command.concept(), CATEGORY_INCOME,
                command.amount());
    }
}
