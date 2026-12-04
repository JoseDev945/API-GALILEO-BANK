package com.galileobank.shared.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.galileobank.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.galileobank.shared.domain.EventPublisher;

/** Con el contexto real: un evento publicado por el puerto llega a un oyente de otro módulo. */
@SpringBootTest
@Import(SpringEventPublisherTest.Oyente.class)
class SpringEventPublisherTest {

    record Prueba(Instant occurredAt) implements DomainEvent {
    }

    @Component
    static class Oyente {
        final List<DomainEvent> recibidos = new ArrayList<>();

        @EventListener
        void alRecibir(Prueba evento) {
            recibidos.add(evento);
        }
    }

    @Autowired
    private EventPublisher publisher;

    @Autowired
    private Oyente oyente;

    @Test
    void entregaElEventoALosOyentes() {
        Prueba evento = new Prueba(Instant.parse("2026-12-04T20:00:00Z"));

        publisher.publish(evento);

        assertThat(oyente.recibidos).containsExactly(evento);
    }
}
