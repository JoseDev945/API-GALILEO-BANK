package com.galileobank.movements.application;

import com.galileobank.shared.domain.Money;
import java.util.UUID;

/**
 * Caso de uso: asienta en el estado de cuenta lo que dejó una transferencia ya ejecutada.
 *
 * <p>Es {@code movements} (y no quien transfiere) quien decide cómo se ve en el estado de cuenta: una sola línea
 * para el que paga (monto + comisión, como la muestra el front) y, si el destino es de Galileo BANK, una línea de
 * ingreso para el que recibe.
 */
public class RecordTransferMovementsUseCase {

    private static final String CATEGORY_TRANSFER = "Transferencia";
    private static final String CATEGORY_INCOME = "Ingreso";

    /**
     * @param destination        cómo se le muestra el destino al que paga
     * @param amount             lo que recibe el destino
     * @param fee                comisión que pagó el cliente
     * @param recipientId        quien recibió el dinero; nulo si salió a otro banco
     * @param recipientAccountId cuenta que recibió el dinero; nulo si salió a otro banco
     */
    public record Command(
            UUID payerId, UUID fromAccountId, String destination, Money amount, Money fee,
            UUID recipientId, UUID recipientAccountId) {
    }

    private final RecordMovementUseCase recordMovement;

    public RecordTransferMovementsUseCase(RecordMovementUseCase recordMovement) {
        this.recordMovement = recordMovement;
    }

    public void execute(Command command) {
        recordMovement.execute(command.payerId(), command.fromAccountId(),
                "Transferencia a " + command.destination(), CATEGORY_TRANSFER,
                command.amount().plus(command.fee()).negate());
        if (command.recipientId() != null) {
            recordMovement.execute(command.recipientId(), command.recipientAccountId(),
                    "Transferencia recibida", CATEGORY_INCOME, command.amount());
        }
    }
}
