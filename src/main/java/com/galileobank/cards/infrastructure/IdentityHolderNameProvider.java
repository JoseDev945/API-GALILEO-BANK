package com.galileobank.cards.infrastructure;

import com.galileobank.cards.application.HolderNameProvider;
import com.galileobank.identity.application.GetHolderNameUseCase;
import java.util.UUID;

/**
 * Adaptador hacia el módulo de identidad: solo conoce su caso de uso público, que devuelve un texto, no sus
 * clases internas.
 */
class IdentityHolderNameProvider implements HolderNameProvider {

    private final GetHolderNameUseCase holderName;

    IdentityHolderNameProvider(GetHolderNameUseCase holderName) {
        this.holderName = holderName;
    }

    @Override
    public String holderNameOf(UUID userId) {
        return holderName.execute(userId);
    }
}
