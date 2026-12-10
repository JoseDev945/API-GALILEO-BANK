package com.galileobank.chat.application;

import com.galileobank.chat.domain.ChatErrors;
import com.galileobank.chat.domain.Message;
import java.util.List;
import java.util.UUID;

/**
 * Caso de uso: los mensajes de una conversación, del más viejo al más nuevo. Sin {@code afterSeq} son los últimos;
 * con él, solo los posteriores a ese número (lo que usa el front para preguntar «¿hay algo nuevo?» sin descargar todo).
 */
public class ListMessagesUseCase {

    static final int DEFAULT_LIMIT = 50;
    static final int MAX_LIMIT = 100;

    private final ChatRepository chats;

    public ListMessagesUseCase(ChatRepository chats) {
        this.chats = chats;
    }

    public List<Message> execute(UUID userId, UUID conversationId, long afterSeq, int limit) {
        chats.findById(conversationId).filter(c -> c.hasMember(userId)).orElseThrow(ChatErrors::notFound);
        int effective = limit < 1 ? DEFAULT_LIMIT : Math.min(limit, MAX_LIMIT);
        return afterSeq > 0
                ? chats.findAfter(conversationId, afterSeq, effective)
                : chats.findLatest(conversationId, effective);
    }
}
