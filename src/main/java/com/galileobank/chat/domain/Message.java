package com.galileobank.chat.domain;

import com.galileobank.shared.domain.Money;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Un mensaje de una conversación: de texto, o la tarjeta de una transferencia que un cliente le hizo al otro.
 * Es un registro histórico: nunca se edita.
 *
 * @param seq          número dentro de la conversación (1, 2, 3…); lo asigna el repositorio al guardar, y es lo
 *                     que usa el front para pedir «solo lo nuevo»
 * @param text         el texto (solo en mensajes de texto)
 * @param amount       lo transferido (solo en tarjetas de transferencia)
 * @param accountLabel cómo se mostró la cuenta destino, p. ej. «Cuenta de ahorros •••• 4444»; nunca el número completo
 */
public record Message(
        UUID id, UUID conversationId, long seq, UUID senderId, Kind kind, String text, Money amount,
        String accountLabel, Instant sentAt) {

    public enum Kind { TEXT, TRANSFER }

    /** Largo máximo de un mensaje de texto. */
    public static final int MAX_TEXT_LENGTH = 1000;

    public Message {
        Objects.requireNonNull(id, "El id no puede ser nulo");
        Objects.requireNonNull(conversationId, "La conversación no puede ser nula");
        Objects.requireNonNull(senderId, "El remitente no puede ser nulo");
        Objects.requireNonNull(kind, "El tipo no puede ser nulo");
        Objects.requireNonNull(sentAt, "La fecha no puede ser nula");
        if (seq < 0) {
            throw new IllegalArgumentException("El número de mensaje no puede ser negativo");
        }
        switch (kind) {
            case TEXT -> {
                if (text == null || text.isBlank()) {
                    throw new IllegalArgumentException("Un mensaje de texto necesita texto");
                }
                text = text.strip();
                if (text.length() > MAX_TEXT_LENGTH) {
                    throw new IllegalArgumentException("El mensaje es demasiado largo");
                }
            }
            case TRANSFER -> {
                Objects.requireNonNull(amount, "La tarjeta de transferencia necesita un monto");
                Objects.requireNonNull(accountLabel, "La tarjeta de transferencia necesita la cuenta");
                if (!amount.isPositive()) {
                    throw new IllegalArgumentException("El monto de la tarjeta debe ser mayor que cero");
                }
            }
            default -> throw new IllegalStateException();
        }
    }

    /** Un mensaje de texto aún sin guardar (el repositorio le pone el número). */
    public static Message text(UUID id, UUID conversationId, UUID senderId, String text, Instant at) {
        return new Message(id, conversationId, 0, senderId, Kind.TEXT, text, null, null, at);
    }

    /** La tarjeta de una transferencia aún sin guardar. */
    public static Message transfer(
            UUID id, UUID conversationId, UUID senderId, Money amount, String accountLabel, Instant at) {
        return new Message(id, conversationId, 0, senderId, Kind.TRANSFER, null, amount, accountLabel, at);
    }

    public Message withSeq(long newSeq) {
        return new Message(id, conversationId, newSeq, senderId, kind, text, amount, accountLabel, sentAt);
    }
}
