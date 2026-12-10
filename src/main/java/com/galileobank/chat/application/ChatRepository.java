package com.galileobank.chat.application;

import com.galileobank.chat.domain.Conversation;
import com.galileobank.chat.domain.Message;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/** Puerto de salida: cómo el módulo guarda y consulta conversaciones y mensajes. */
public interface ChatRepository {

    /**
     * La conversación de la pareja, creándola si no existe, en una sola operación atómica: dos transferencias
     * simultáneas entre los mismos clientes no crean dos conversaciones.
     */
    Conversation findOrCreate(UUID memberX, UUID memberY, Supplier<UUID> newId);

    Optional<Conversation> findById(UUID conversationId);

    List<Conversation> findByMember(UUID userId);

    /** Guarda el mensaje dándole el siguiente número de la conversación (atómico) y lo devuelve ya numerado. */
    Message append(Message draft);

    Optional<Message> findLast(UUID conversationId);

    /** Los últimos {@code limit} mensajes, del más viejo al más nuevo. */
    List<Message> findLatest(UUID conversationId, int limit);

    /** Hasta {@code limit} mensajes con número mayor que {@code afterSeq}, del más viejo al más nuevo. */
    List<Message> findAfter(UUID conversationId, long afterSeq, int limit);

    /** Mensajes de la otra persona que {@code userId} aún no ha visto. */
    long countUnread(UUID conversationId, UUID userId);

    /** Marca como visto hasta {@code seq} (atómico y nunca hacia atrás). */
    void markRead(UUID conversationId, UUID userId, long seq);
}
