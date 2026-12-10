package com.galileobank.chat.infrastructure;

import com.galileobank.chat.application.ChatRepository;
import com.galileobank.chat.domain.Conversation;
import com.galileobank.chat.domain.Message;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/**
 * Adaptador <b>en memoria</b> solo para desarrollo y pruebas (se pierde al reiniciar). Todo va bajo un mismo
 * cerrojo: es lo más simple que garantiza lo atómico que pide el puerto. El de SQL Server llega aparte
 * (el número de mensaje será una secuencia por conversación, con clave única).
 */
@Repository
@ConditionalOnProperty(name = "galileo.persistence", havingValue = "memory", matchIfMissing = true)
class InMemoryChatRepository implements ChatRepository {

    private record Pair(UUID low, UUID high) {
    }

    private final Map<UUID, Conversation> conversations = new HashMap<>();
    private final Map<Pair, UUID> byPair = new HashMap<>();
    private final Map<UUID, List<Message>> messages = new HashMap<>();

    @Override
    public synchronized Conversation findOrCreate(UUID memberX, UUID memberY, Supplier<UUID> newId) {
        Pair pair = memberX.compareTo(memberY) < 0 ? new Pair(memberX, memberY) : new Pair(memberY, memberX);
        UUID existing = byPair.get(pair);
        if (existing != null) {
            return conversations.get(existing);
        }
        Conversation created = Conversation.between(newId.get(), memberX, memberY);
        conversations.put(created.id(), created);
        byPair.put(pair, created.id());
        messages.put(created.id(), new ArrayList<>());
        return created;
    }

    @Override
    public synchronized Optional<Conversation> findById(UUID conversationId) {
        return Optional.ofNullable(conversations.get(conversationId));
    }

    @Override
    public synchronized List<Conversation> findByMember(UUID userId) {
        return conversations.values().stream().filter(c -> c.hasMember(userId)).toList();
    }

    @Override
    public synchronized Message append(Message draft) {
        List<Message> list = messages.get(draft.conversationId());
        if (list == null) {
            throw new IllegalArgumentException("La conversación no existe");
        }
        Message saved = draft.withSeq(list.size() + 1L);
        list.add(saved);
        return saved;
    }

    @Override
    public synchronized Optional<Message> findLast(UUID conversationId) {
        List<Message> list = messages.getOrDefault(conversationId, List.of());
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(list.size() - 1));
    }

    @Override
    public synchronized List<Message> findLatest(UUID conversationId, int limit) {
        List<Message> list = messages.getOrDefault(conversationId, List.of());
        return List.copyOf(list.subList(Math.max(0, list.size() - limit), list.size()));
    }

    @Override
    public synchronized List<Message> findAfter(UUID conversationId, long afterSeq, int limit) {
        return messages.getOrDefault(conversationId, List.of()).stream()
                .filter(m -> m.seq() > afterSeq).limit(limit).toList();
    }

    @Override
    public synchronized long countUnread(UUID conversationId, UUID userId) {
        Conversation conversation = conversations.get(conversationId);
        if (conversation == null) {
            return 0;
        }
        long lastRead = conversation.lastReadBy(userId);
        return messages.getOrDefault(conversationId, List.of()).stream()
                .filter(m -> m.seq() > lastRead && !m.senderId().equals(userId)).count();
    }

    @Override
    public synchronized void markRead(UUID conversationId, UUID userId, long seq) {
        conversations.computeIfPresent(conversationId, (id, c) -> c.markRead(userId, seq));
    }
}
