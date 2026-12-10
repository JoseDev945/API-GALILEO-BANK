package com.galileobank.movements.infrastructure;

import com.galileobank.movements.application.RecordTransferMovementsUseCase;
import com.galileobank.transfers.events.TransferCompleted;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Reacciona al evento de transferencias: asienta los movimientos. Solo conoce el evento público, no sus clases internas. */
@Component
class TransferCompletedListener {

    private final RecordTransferMovementsUseCase recordTransfer;

    TransferCompletedListener(RecordTransferMovementsUseCase recordTransfer) {
        this.recordTransfer = recordTransfer;
    }

    @EventListener
    void on(TransferCompleted event) {
        recordTransfer.execute(new RecordTransferMovementsUseCase.Command(
                event.payerId(), event.fromAccountId(), event.destination(), event.amount(), event.fee(),
                event.recipientId(), event.recipientAccountId()));
    }
}
