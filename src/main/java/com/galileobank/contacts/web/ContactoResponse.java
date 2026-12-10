package com.galileobank.contacts.web;

import com.galileobank.contacts.domain.FrequentContact;
import io.swagger.v3.oas.annotations.media.Schema;

/** Contacto frecuente; mismos campos que {@code Contact} del front. */
@Schema(description = "Persona a la que el cliente ya le envió dinero en Galileo BANK.")
public record ContactoResponse(
        @Schema(description = "Id del cliente de Galileo BANK que recibió los envíos") String id,
        @Schema(example = "Luis Pérez") String nombre,
        @Schema(description = "Dos letras para el círculo", example = "LP") String iniciales,
        @Schema(description = "Color del círculo; se deduce del id, así que no cambia de un día a otro",
                allowableValues = {"blue", "gold", "green", "navy"}) String tone) {

    private static final String[] TONES = {"blue", "gold", "green", "navy"};

    static ContactoResponse from(FrequentContact contact) {
        return new ContactoResponse(contact.contactId().toString(), contact.name(), contact.initials(),
                TONES[Math.floorMod(contact.contactId().hashCode(), TONES.length)]);
    }
}
