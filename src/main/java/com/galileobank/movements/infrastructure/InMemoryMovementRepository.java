package com.galileobank.movements.infrastructure;

import com.galileobank.movements.application.MovementRepository;
import com.galileobank.movements.domain.Movement;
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
class InMemoryMovementRepository implements MovementRepository {

    private final Map<UUID, Movement> movements = new ConcurrentHashMap<>();

    @Override
    public void save(Movement movement) {
        movements.put(movement.id(), movement);
    }

    @Override
    public List<Movement> findByOwner(UUID ownerId, UUID accountId) {
        return movements.values().stream()
                .filter(m -> m.ownerId().equals(ownerId))
                .filter(m -> accountId == null || m.accountId().equals(accountId))
                // Los ids son UUIDv7 (ordenables por tiempo): desempatan movimientos del mismo instante.
                .sorted(Comparator.comparing(Movement::occurredAt).thenComparing(Movement::id).reversed())
                .toList();
    }
}
