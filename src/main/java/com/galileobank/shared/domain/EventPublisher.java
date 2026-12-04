package com.galileobank.shared.domain;

/** Puerto de salida: publica un evento para que lo escuchen otros módulos. */
public interface EventPublisher {

    void publish(DomainEvent event);
}
