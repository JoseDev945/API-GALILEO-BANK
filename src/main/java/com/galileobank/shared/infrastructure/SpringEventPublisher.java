package com.galileobank.shared.infrastructure;

import com.galileobank.shared.domain.DomainEvent;
import com.galileobank.shared.domain.EventPublisher;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Publica los eventos dentro del mismo proceso con el bus de eventos de Spring.
 *
 * <p>Es síncrono: los oyentes corren en el mismo hilo, y si uno falla el error llega a quien publicó.
 * Cuando se use base de datos habrá que publicar <i>después</i> de confirmar la transacción (outbox o
 * {@code @TransactionalEventListener}) para no anunciar algo que luego se deshace.
 */
@Component
class SpringEventPublisher implements EventPublisher {

    private final ApplicationEventPublisher delegate;

    SpringEventPublisher(ApplicationEventPublisher delegate) {
        this.delegate = delegate;
    }

    @Override
    public void publish(DomainEvent event) {
        delegate.publishEvent(event);
    }
}
