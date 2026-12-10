package com.galileobank.cards.infrastructure;

import com.galileobank.cards.application.HolderNameProvider;
import com.galileobank.identity.api.IdentityApi;
import java.util.UUID;

/**
 * Adaptador hacia el módulo de identidad: solo conoce la API publicada de identidad, que devuelve un texto, no sus
 * clases internas.
 */
class IdentityHolderNameProvider implements HolderNameProvider {

    private final IdentityApi identity;

    IdentityHolderNameProvider(IdentityApi identity) {
        this.identity = identity;
    }

    @Override
    public String holderNameOf(UUID userId) {
        return identity.holderNameOf(userId);
    }
}
