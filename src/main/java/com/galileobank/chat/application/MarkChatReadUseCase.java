package com.galileobank.chat.application;

import com.galileobank.chat.domain.ChatErrors;
import com.galileobank.chat.domain.Message;
import java.util.UUID;

/** Caso de uso: el cliente abrió el chat, así que todo lo que había queda visto. Es idempotente. */
public class MarkChatReadUseCase {

    private final ChatRepository chats;

    public MarkChatReadUseCase(ChatRepository chats) {
        this.chats = chats;
    }

    public void execute(UUID userId, UUID conversationId) {
        chats.findById(conversationId).filter(c -> c.hasMember(userId)).orElseThrow(ChatErrors::notFound);
        chats.findLast(conversationId).map(Message::seq).ifPresent(seq -> chats.markRead(conversationId, userId, seq));
    }
}
