package com.galileobank.cards.infrastructure;

import com.galileobank.cards.application.CardRepository;
import com.galileobank.cards.domain.Card;
import com.galileobank.cards.domain.CardErrors;
import com.galileobank.cards.domain.CardType;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.UnaryOperator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/** Adaptador <b>en memoria</b> solo para desarrollo y pruebas (se pierde al reiniciar). El de SQL Server llega aparte. */
@Repository
@ConditionalOnProperty(name = "galileo.persistence", havingValue = "memory", matchIfMissing = true)
class InMemoryCardRepository implements CardRepository {

    /** Una tarjeta con su orden de emisión (los UUIDv7 no ordenan dentro del mismo milisegundo). */
    private record Entry(long sequence, Card card) {
    }

    private final Map<UUID, Entry> cards = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    @Override
    public void save(Card card) {
        cards.compute(card.id(), (id, previous) ->
                new Entry(previous == null ? sequence.incrementAndGet() : previous.sequence(), card));
    }

    @Override
    public List<Card> findByOwner(UUID ownerId) {
        return cards.values().stream()
                .filter(e -> e.card().ownerId().equals(ownerId))
                .sorted(java.util.Comparator.comparingLong(Entry::sequence))
                .map(Entry::card)
                .toList();
    }

    @Override
    public boolean existsByOwnerAndType(UUID ownerId, CardType type) {
        return cards.values().stream().anyMatch(e -> e.card().ownerId().equals(ownerId) && e.card().type() == type);
    }

    @Override
    public Optional<Card> findById(UUID id) {
        return Optional.ofNullable(cards.get(id)).map(Entry::card);
    }

    @Override
    public Card update(UUID cardId, UnaryOperator<Card> change) {
        // compute es atómico por clave: si change lanza, el valor anterior se conserva.
        Entry updated = cards.computeIfPresent(cardId, (id, current) -> new Entry(current.sequence(), change.apply(current.card())));
        if (updated == null) {
            throw CardErrors.notFound();
        }
        return updated.card();
    }
}
