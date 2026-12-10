package com.galileobank.payments.infrastructure;

import com.galileobank.payments.application.ScheduledPaymentRepository;
import com.galileobank.payments.domain.ScheduledPayment;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/** Adaptador <b>en memoria</b> solo para desarrollo y pruebas (se pierde al reiniciar). El de SQL Server llega aparte. */
@Repository
@ConditionalOnProperty(name = "galileo.persistence", havingValue = "memory", matchIfMissing = true)
class InMemoryScheduledPaymentRepository implements ScheduledPaymentRepository {

    /** Un pago con su orden de llegada (los UUIDv7 no ordenan dentro del mismo milisegundo). */
    private record Entry(long sequence, ScheduledPayment payment) {
    }

    private final Map<UUID, Entry> payments = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    @Override
    public void save(ScheduledPayment payment) {
        payments.compute(payment.id(), (id, previous) ->
                new Entry(previous == null ? sequence.incrementAndGet() : previous.sequence(), payment));
    }

    @Override
    public List<ScheduledPayment> findByOwner(UUID ownerId) {
        return payments.values().stream()
                .filter(e -> e.payment().ownerId().equals(ownerId))
                .sorted(Comparator.<Entry, java.time.LocalDate>comparing(e -> e.payment().dueDate())
                        .thenComparingLong(Entry::sequence))
                .map(Entry::payment)
                .toList();
    }

    @Override
    public List<ScheduledPayment> findDueUntil(LocalDate lastDay) {
        return payments.values().stream()
                .filter(e -> !e.payment().dueDate().isAfter(lastDay))
                .sorted(Comparator.<Entry, LocalDate>comparing(e -> e.payment().dueDate())
                        .thenComparingLong(Entry::sequence))
                .map(Entry::payment)
                .toList();
    }

    @Override
    public Optional<ScheduledPayment> removeByIdAndOwner(UUID id, UUID ownerId) {
        AtomicReference<ScheduledPayment> removed = new AtomicReference<>();
        // computeIfPresent es atómico por clave: comprobar el dueño y quitar no admiten un paso intermedio,
        // así que si dos peticiones compiten, solo una se lleva el pago.
        payments.computeIfPresent(id, (key, entry) -> {
            if (entry.payment().ownerId().equals(ownerId)) {
                removed.set(entry.payment());
                return null;
            }
            return entry;
        });
        return Optional.ofNullable(removed.get());
    }
}
