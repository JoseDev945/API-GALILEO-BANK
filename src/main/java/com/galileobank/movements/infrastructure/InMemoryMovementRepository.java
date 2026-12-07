package com.galileobank.movements.infrastructure;

import com.galileobank.movements.application.MovementRepository;
import com.galileobank.movements.domain.Movement;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/** Adaptador <b>en memoria</b> solo para desarrollo y pruebas (se pierde al reiniciar). El de SQL Server llega aparte. */
@Repository
@ConditionalOnProperty(name = "galileo.persistence", havingValue = "memory", matchIfMissing = true)
class InMemoryMovementRepository implements MovementRepository {

    /** Un movimiento con su orden de llegada, que desempata los del mismo instante. */
    private record Entry(long sequence, Movement movement) {
    }

    private final Map<UUID, Entry> movements = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    @Override
    public void save(Movement movement) {
        // Si se guarda otra vez el mismo id se conserva su lugar original en el orden.
        movements.compute(movement.id(), (id, previous) ->
                new Entry(previous == null ? sequence.incrementAndGet() : previous.sequence(), movement));
    }

    @Override
    public List<Movement> findByOwner(UUID ownerId, UUID accountId) {
        // Los UUIDv7 NO sirven para desempatar: dentro del mismo milisegundo sus bits son aleatorios.
        // El último asentado va primero (en SQL Server lo dará la columna de identidad).
        return movements.values().stream()
                .filter(e -> e.movement().ownerId().equals(ownerId))
                .filter(e -> accountId == null || e.movement().accountId().equals(accountId))
                .sorted(Comparator.comparing((Entry e) -> e.movement().occurredAt())
                        .thenComparingLong(Entry::sequence).reversed())
                .map(Entry::movement)
                .toList();
    }
}
