package com.galileobank.payments.infrastructure;

import com.galileobank.payments.application.PaymentReceiptRepository;
import com.galileobank.payments.domain.PaymentReceipt;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/** Adaptador <b>en memoria</b> solo para desarrollo y pruebas (se pierde al reiniciar). El de SQL Server llega aparte. */
@Repository
@ConditionalOnProperty(name = "galileo.persistence", havingValue = "memory", matchIfMissing = true)
class InMemoryPaymentReceiptRepository implements PaymentReceiptRepository {

    /** Un comprobante con su orden de llegada (dos cobros en el mismo instante no se desordenan). */
    private record Entry(long sequence, PaymentReceipt receipt) {
    }

    private final List<Entry> entries = new CopyOnWriteArrayList<>();
    private final AtomicLong sequence = new AtomicLong();

    @Override
    public void save(PaymentReceipt receipt) {
        entries.add(new Entry(sequence.incrementAndGet(), receipt));
    }

    @Override
    public List<PaymentReceipt> findLatestByOwner(UUID ownerId, int limit) {
        return entries.stream()
                .filter(e -> e.receipt().ownerId().equals(ownerId))
                .sorted(Comparator.<Entry, java.time.Instant>comparing(e -> e.receipt().paidAt())
                        .thenComparingLong(Entry::sequence).reversed())
                .limit(limit)
                .map(Entry::receipt)
                .toList();
    }
}
