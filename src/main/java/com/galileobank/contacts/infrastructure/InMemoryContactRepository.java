package com.galileobank.contacts.infrastructure;

import com.galileobank.contacts.application.ContactRepository;
import com.galileobank.contacts.domain.FrequentContact;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/** Adaptador <b>en memoria</b> solo para desarrollo y pruebas (se pierde al reiniciar). El de SQL Server llega aparte. */
@Repository
@ConditionalOnProperty(name = "galileo.persistence", havingValue = "memory", matchIfMissing = true)
class InMemoryContactRepository implements ContactRepository {

    private record Key(UUID ownerId, UUID contactId) {
    }

    private final Map<Key, FrequentContact> contacts = new ConcurrentHashMap<>();

    @Override
    public void recordSend(UUID ownerId, UUID contactId, String name, Instant at) {
        // compute es atómico por clave: dos envíos simultáneos al mismo contacto no pierden ninguna cuenta.
        contacts.compute(new Key(ownerId, contactId), (key, previous) ->
                previous == null ? FrequentContact.first(ownerId, contactId, name, at) : previous.sentAgain(name, at));
    }

    @Override
    public List<FrequentContact> findTop(UUID ownerId, int limit) {
        return contacts.values().stream()
                .filter(c -> c.ownerId().equals(ownerId))
                .sorted(Comparator.comparingInt(FrequentContact::sendCount).reversed()
                        .thenComparing(Comparator.comparing(FrequentContact::lastSentAt).reversed())
                        .thenComparing(FrequentContact::contactId))
                .limit(limit)
                .toList();
    }
}
