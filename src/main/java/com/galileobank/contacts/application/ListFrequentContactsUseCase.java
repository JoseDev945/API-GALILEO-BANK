package com.galileobank.contacts.application;

import com.galileobank.contacts.domain.FrequentContact;
import java.util.List;
import java.util.UUID;

/** Caso de uso: los contactos frecuentes del cliente para la pantalla de transferencias. */
public class ListFrequentContactsUseCase {

    static final int DEFAULT_LIMIT = 8;
    static final int MAX_LIMIT = 20;

    private final ContactRepository contacts;

    public ListFrequentContactsUseCase(ContactRepository contacts) {
        this.contacts = contacts;
    }

    /** El id sale del token: nadie ve los contactos de otro. Un límite menor que 1 usa {@value #DEFAULT_LIMIT}; nunca más de {@value #MAX_LIMIT}. */
    public List<FrequentContact> execute(UUID ownerId, int limit) {
        return contacts.findTop(ownerId, limit < 1 ? DEFAULT_LIMIT : Math.min(limit, MAX_LIMIT));
    }
}
