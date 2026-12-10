package com.galileobank.contacts.application;

import com.galileobank.contacts.domain.FrequentContact;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Puerto de salida: cómo el módulo guarda y consulta los contactos frecuentes. */
public interface ContactRepository {

    /**
     * Registra un envío del cliente a ese contacto en una sola operación atómica: crea el contacto o le suma uno
     * (dos envíos simultáneos no pierden la cuenta).
     */
    void recordSend(UUID ownerId, UUID contactId, String name, Instant at);

    /** Los {@code limit} más frecuentes del cliente: más envíos primero; a igual cantidad, el más reciente primero. */
    List<FrequentContact> findTop(UUID ownerId, int limit);
}
