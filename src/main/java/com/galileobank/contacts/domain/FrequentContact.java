package com.galileobank.contacts.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Una persona a la que el cliente ya le envió dinero dentro de Galileo BANK. Se arma sola a partir de las
 * transferencias a terceros: entre más veces le envía, más arriba aparece.
 *
 * @param name     nombre tal como se le muestra al cliente («Luis Pérez»)
 * @param sendCount cuántas veces le ha enviado (siempre al menos 1)
 */
public record FrequentContact(UUID ownerId, UUID contactId, String name, int sendCount, Instant lastSentAt) {

    public FrequentContact {
        Objects.requireNonNull(ownerId, "El cliente no puede ser nulo");
        Objects.requireNonNull(contactId, "El contacto no puede ser nulo");
        Objects.requireNonNull(name, "El nombre no puede ser nulo");
        Objects.requireNonNull(lastSentAt, "La fecha no puede ser nula");
        if (name.isBlank()) {
            throw new IllegalArgumentException("El nombre del contacto no puede estar vacío");
        }
        if (sendCount < 1) {
            throw new IllegalArgumentException("Un contacto frecuente tiene al menos un envío");
        }
        name = name.strip();
    }

    public static FrequentContact first(UUID ownerId, UUID contactId, String name, Instant at) {
        return new FrequentContact(ownerId, contactId, name, 1, at);
    }

    /** Un envío más: sube el conteo, se queda con el nombre actual y con la fecha más reciente. */
    public FrequentContact sentAgain(String currentName, Instant at) {
        return new FrequentContact(ownerId, contactId, currentName, sendCount + 1,
                at.isAfter(lastSentAt) ? at : lastSentAt);
    }

    /** Las dos letras que van en el círculo: inicial del primer nombre y del último apellido. */
    public String initials() {
        String[] words = name.split("\\s+");
        String first = words[0].substring(0, 1);
        String last = words.length > 1 ? words[words.length - 1].substring(0, 1) : "";
        return (first + last).toUpperCase(java.util.Locale.ROOT);
    }
}
