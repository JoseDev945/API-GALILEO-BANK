package com.galileobank.payments.infrastructure;

import com.galileobank.payments.application.PaymentReminderLog;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Adaptador <b>en memoria</b> solo para desarrollo y pruebas (al reiniciar se vuelve a avisar). El de SQL Server llega aparte. */
@Component
@ConditionalOnProperty(name = "galileo.persistence", havingValue = "memory", matchIfMissing = true)
class InMemoryPaymentReminderLog implements PaymentReminderLog {

    private final Set<UUID> reminded = ConcurrentHashMap.newKeySet();

    @Override
    public boolean claim(UUID paymentId) {
        return reminded.add(paymentId); // add es atómico: solo uno gana
    }

    @Override
    public void release(UUID paymentId) {
        reminded.remove(paymentId);
    }
}
