package com.galileobank.cards.application;

import com.galileobank.cards.domain.Card;
import com.galileobank.cards.domain.CardType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** Puerto de salida: cómo el módulo guarda y consulta tarjetas. */
public interface CardRepository {

    void save(Card card);

    /** Tarjetas del cliente, en el orden en que se emitieron. */
    List<Card> findByOwner(UUID ownerId);

    boolean existsByOwnerAndType(UUID ownerId, CardType type);

    Optional<Card> findById(UUID id);

    /**
     * Cambia una tarjeta de forma <b>atómica</b> (lectura, cambio y guardado sin que otra petición se cuele):
     * dos PATCH simultáneos sobre interruptores distintos no se pisan. Si no existe lanza
     * {@code TARJETA_NO_ENCONTRADA}.
     */
    Card update(UUID cardId, UnaryOperator<Card> change);
}
