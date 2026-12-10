package com.galileobank.contacts.infrastructure;

import com.galileobank.contacts.application.ContactRepository;
import com.galileobank.contacts.application.ListFrequentContactsUseCase;
import com.galileobank.contacts.application.RecordFrequentContactUseCase;
import com.galileobank.identity.api.IdentityApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cablea el módulo de contactos: casos de uso (clases Java puras) y adaptadores. */
@Configuration
class ContactsConfig {

    @Bean
    RecordFrequentContactUseCase recordFrequentContactUseCase(ContactRepository contacts, IdentityApi identity) {
        return new RecordFrequentContactUseCase(contacts, identity);
    }

    @Bean
    ListFrequentContactsUseCase listFrequentContactsUseCase(ContactRepository contacts) {
        return new ListFrequentContactsUseCase(contacts);
    }
}
