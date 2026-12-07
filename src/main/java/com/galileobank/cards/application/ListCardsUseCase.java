package com.galileobank.cards.application;

import com.galileobank.cards.domain.Card;
import java.util.List;
import java.util.UUID;

/** Caso de uso: las tarjetas del cliente para la pantalla "Mis tarjetas". */
public class ListCardsUseCase {

    private final CardRepository cards;

    public ListCardsUseCase(CardRepository cards) {
        this.cards = cards;
    }

    /** Solo devuelve tarjetas del cliente indicado: el id sale del token, nunca de la petición. */
    public List<Card> execute(UUID ownerId) {
        return cards.findByOwner(ownerId);
    }
}
