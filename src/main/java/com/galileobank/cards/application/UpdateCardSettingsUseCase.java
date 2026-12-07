package com.galileobank.cards.application;

import com.galileobank.cards.domain.Card;
import com.galileobank.cards.domain.CardErrors;
import java.util.UUID;

/** Caso de uso: bloquear/desbloquear la tarjeta y activar o no las compras en línea y el uso internacional. */
public class UpdateCardSettingsUseCase {

    private final CardRepository cards;

    public UpdateCardSettingsUseCase(CardRepository cards) {
        this.cards = cards;
    }

    /**
     * Cambia solo los interruptores enviados ({@code null} = sin cambio). Una tarjeta ajena responde igual que
     * una inexistente.
     */
    public Card execute(UUID ownerId, UUID cardId, Boolean blocked, Boolean onlinePurchases, Boolean international) {
        cards.findById(cardId).filter(c -> c.ownerId().equals(ownerId)).orElseThrow(CardErrors::notFound);
        // El dueño de una tarjeta no cambia nunca, así que comprobarlo antes basta; el cambio en sí es atómico.
        return cards.update(cardId, c -> c.withSettings(blocked, onlinePurchases, international));
    }
}
