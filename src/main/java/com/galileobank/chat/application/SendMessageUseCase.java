package com.galileobank.chat.application;

import com.galileobank.chat.domain.ChatErrors;
import com.galileobank.chat.domain.Conversation;
import com.galileobank.chat.domain.Message;
import com.galileobank.shared.domain.IdGenerator;
import java.time.Clock;
import java.util.UUID;

/** Caso de uso: un cliente escribe un mensaje de texto en una de sus conversaciones. */
public class SendMessageUseCase {

    private final ChatRepository chats;
    private final IdGenerator ids;
    private final Clock clock;

    public SendMessageUseCase(ChatRepository chats, IdGenerator ids, Clock clock) {
        this.chats = chats;
        this.ids = ids;
        this.clock = clock;
    }

    /** El remitente sale del token, nunca de la petición: nadie escribe a nombre de otro. */
    public Message execute(UUID senderId, UUID conversationId, String text) {
        Conversation conversation = chats.findById(conversationId)
                .filter(c -> c.hasMember(senderId))
                .orElseThrow(ChatErrors::notFound);
        String clean = text == null ? "" : text.strip();
        if (clean.isEmpty()) {
            throw ChatErrors.emptyMessage();
        }
        if (clean.length() > Message.MAX_TEXT_LENGTH) {
            throw ChatErrors.messageTooLong(Message.MAX_TEXT_LENGTH);
        }
        return chats.append(Message.text(ids.next(), conversation.id(), senderId, clean, clock.instant()));
    }
}
