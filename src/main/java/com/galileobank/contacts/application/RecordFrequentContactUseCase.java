package com.galileobank.contacts.application;

import com.galileobank.identity.api.IdentityApi;
import com.galileobank.shared.domain.PersonName;
import java.time.Instant;
import java.util.UUID;

/**
 * Caso de uso: anota que el cliente le envió dinero a otro cliente de Galileo BANK. Entre cuentas propias o a otro
 * banco no hay contacto que anotar (a otro banco no se sabe quién es).
 */
public class RecordFrequentContactUseCase {

    /** @param recipientId el cliente que recibió; nulo si salió a otro banco */
    public record Command(UUID ownerId, UUID recipientId, Instant occurredAt) {
    }

    private final ContactRepository contacts;
    private final IdentityApi identity;

    public RecordFrequentContactUseCase(ContactRepository contacts, IdentityApi identity) {
        this.contacts = contacts;
        this.identity = identity;
    }

    public void execute(Command command) {
        if (command.recipientId() == null || command.recipientId().equals(command.ownerId())) {
            return;
        }
        contacts.recordSend(command.ownerId(), command.recipientId(),
                PersonName.titleCase(identity.holderNameOf(command.recipientId())), command.occurredAt());
    }
}
