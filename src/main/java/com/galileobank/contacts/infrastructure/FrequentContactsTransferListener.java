package com.galileobank.contacts.infrastructure;

import com.galileobank.contacts.application.RecordFrequentContactUseCase;
import com.galileobank.transfers.events.TransferCompleted;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Reacciona a las transferencias: anota a quién se le envió. Solo conoce el evento público de transferencias. */
@Component
class FrequentContactsTransferListener {

    private static final Logger LOG = LoggerFactory.getLogger(FrequentContactsTransferListener.class);

    private final RecordFrequentContactUseCase record;

    FrequentContactsTransferListener(RecordFrequentContactUseCase record) {
        this.record = record;
    }

    @EventListener
    void on(TransferCompleted event) {
        try {
            record.execute(new RecordFrequentContactUseCase.Command(
                    event.payerId(), event.recipientId(), event.occurredAt()));
        } catch (RuntimeException e) {
            // Los eventos son síncronos y el dinero ya se movió: una libreta de contactos que falla nunca debe
            // hacer fallar la transferencia que ya ocurrió.
            LOG.warn("No se pudo anotar el contacto frecuente de la transferencia {}", event.transferId(), e);
        }
    }
}
