package com.galileobank.chat.infrastructure;

import com.galileobank.chat.application.RecordTransferMessageUseCase;
import com.galileobank.transfers.events.TransferCompleted;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Reacciona a las transferencias: deja la tarjeta en el chat de los dos clientes. Solo conoce el evento público. */
@Component
class ChatTransferListener {

    private static final Logger LOG = LoggerFactory.getLogger(ChatTransferListener.class);

    private final RecordTransferMessageUseCase record;

    ChatTransferListener(RecordTransferMessageUseCase record) {
        this.record = record;
    }

    @EventListener
    void on(TransferCompleted event) {
        try {
            record.execute(new RecordTransferMessageUseCase.Command(
                    event.payerId(), event.recipientId(), event.amount(), event.destination(), event.occurredAt()));
        } catch (RuntimeException e) {
            // Los eventos son síncronos y el dinero ya se movió: el chat nunca debe hacer fallar una transferencia hecha.
            LOG.warn("No se pudo dejar la tarjeta de la transferencia {} en el chat", event.transferId(), e);
        }
    }
}
