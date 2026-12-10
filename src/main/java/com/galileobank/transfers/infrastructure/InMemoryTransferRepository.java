package com.galileobank.transfers.infrastructure;

import com.galileobank.shared.domain.Money;
import com.galileobank.transfers.application.TransferRepository;
import com.galileobank.transfers.domain.Transfer;
import com.galileobank.transfers.domain.TransferMode;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/** Adaptador <b>en memoria</b> solo para desarrollo y pruebas (se pierde al reiniciar). El de SQL Server llega aparte. */
@Repository
@ConditionalOnProperty(name = "galileo.persistence", havingValue = "memory", matchIfMissing = true)
class InMemoryTransferRepository implements TransferRepository {

    private final Map<UUID, Transfer> transfers = new ConcurrentHashMap<>();

    @Override
    public void save(Transfer transfer) {
        transfers.put(transfer.id(), transfer);
    }

    @Override
    public boolean existsByReference(String reference) {
        return transfers.values().stream().anyMatch(t -> t.reference().equals(reference));
    }

    @Override
    public Money sentOutsideOwnAccounts(UUID ownerId, Instant from, Instant to) {
        return transfers.values().stream()
                .filter(t -> t.ownerId().equals(ownerId) && t.mode() != TransferMode.PROPIAS)
                .filter(t -> !t.occurredAt().isBefore(from) && t.occurredAt().isBefore(to))
                .map(Transfer::amount)
                .reduce(Money.ZERO, Money::plus);
    }
}
