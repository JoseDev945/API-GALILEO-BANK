package com.galileobank.shared.domain;

import java.time.Instant;

/**
 * Algo que ya ocurrió en un módulo y que otros módulos pueden necesitar saber (p. ej. "la cuenta
 * se activó"). Los módulos se comunican con eventos en vez de llamarse entre sí: así no se
 * conocen, y si un módulo pasa a ser un microservicio, el evento viaja por una cola sin cambiar
 * el código del que lo publica.
 *
 * <p>Los eventos se nombran en pasado y no llevan datos sensibles.
 */
public interface DomainEvent {

    Instant occurredAt();
}
