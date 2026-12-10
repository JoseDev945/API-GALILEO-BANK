package com.galileobank.chat.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Una conversación entre dos clientes. Hay una sola por pareja, sin importar quién la inició.
 *
 * <p>Los miembros se guardan en orden ({@code memberA < memberB}) para que la pareja se reconozca igual en
 * ambos sentidos. Lo leído se lleva por número de mensaje, no por hora: dos mensajes en el mismo instante no se
 * confunden.
 *
 * @param lastReadA número del último mensaje que {@code memberA} ya vio (0 = ninguno)
 */
public record Conversation(UUID id, UUID memberA, UUID memberB, long lastReadA, long lastReadB) {

    public Conversation {
        Objects.requireNonNull(id, "El id no puede ser nulo");
        Objects.requireNonNull(memberA, "El primer miembro no puede ser nulo");
        Objects.requireNonNull(memberB, "El segundo miembro no puede ser nulo");
        if (memberA.compareTo(memberB) >= 0) {
            throw new IllegalArgumentException("Los miembros deben ser dos clientes distintos y estar en orden");
        }
        if (lastReadA < 0 || lastReadB < 0) {
            throw new IllegalArgumentException("Lo leído no puede ser negativo");
        }
    }

    /** Una conversación nueva entre dos clientes distintos, sin nada leído. */
    public static Conversation between(UUID id, UUID x, UUID y) {
        if (x.equals(y)) {
            throw new IllegalArgumentException("Una conversación necesita dos clientes distintos");
        }
        return x.compareTo(y) < 0 ? new Conversation(id, x, y, 0, 0) : new Conversation(id, y, x, 0, 0);
    }

    public boolean hasMember(UUID userId) {
        return memberA.equals(userId) || memberB.equals(userId);
    }

    /** El otro cliente de la conversación, visto desde {@code userId}. */
    public UUID otherThan(UUID userId) {
        if (!hasMember(userId)) {
            throw new IllegalArgumentException("Ese cliente no es parte de la conversación");
        }
        return memberA.equals(userId) ? memberB : memberA;
    }

    public long lastReadBy(UUID userId) {
        otherThan(userId); // valida la pertenencia
        return memberA.equals(userId) ? lastReadA : lastReadB;
    }

    /** Marca como visto hasta {@code seq}; nunca retrocede (un mensaje ya visto no vuelve a ser nuevo). */
    public Conversation markRead(UUID userId, long seq) {
        long current = lastReadBy(userId);
        if (seq <= current) {
            return this;
        }
        return memberA.equals(userId)
                ? new Conversation(id, memberA, memberB, seq, lastReadB)
                : new Conversation(id, memberA, memberB, lastReadA, seq);
    }
}
