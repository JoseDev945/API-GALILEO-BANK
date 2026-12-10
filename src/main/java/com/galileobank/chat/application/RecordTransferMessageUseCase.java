package com.galileobank.chat.application;

import com.galileobank.chat.domain.Conversation;
import com.galileobank.chat.domain.Message;
import com.galileobank.shared.domain.IdGenerator;
import com.galileobank.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;

/**
 * Caso de uso: cuando un cliente le transfiere a otro cliente de Galileo BANK, la transferencia queda como una
 * tarjeta en el chat de ambos. Así también nace la conversación: <b>solo se puede chatear con quien ya hubo una
 * transferencia</b>, regla que evita que un desconocido escriba a cualquiera.
 */
public class RecordTransferMessageUseCase {

    /** @param recipientId el cliente que recibió; nulo si salió a otro banco */
    public record Command(UUID payerId, UUID recipientId, Money amount, String accountLabel, Instant occurredAt) {
    }

    private final ChatRepository chats;
    private final IdGenerator ids;

    public RecordTransferMessageUseCase(ChatRepository chats, IdGenerator ids) {
        this.chats = chats;
        this.ids = ids;
    }

    public void execute(Command command) {
        if (command.recipientId() == null || command.recipientId().equals(command.payerId())) {
            return; // a otro banco o entre cuentas propias: no hay con quién chatear
        }
        Conversation conversation = chats.findOrCreate(command.payerId(), command.recipientId(), ids::next);
        chats.append(Message.transfer(ids.next(), conversation.id(), command.payerId(), command.amount(),
                command.accountLabel(), command.occurredAt()));
    }
}
