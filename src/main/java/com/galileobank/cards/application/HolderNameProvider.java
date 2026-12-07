package com.galileobank.cards.application;

import java.util.UUID;

/** Puerto de salida: cómo se llama el cliente tal como va impreso en la tarjeta (lo resuelve el módulo de identidad). */
public interface HolderNameProvider {

    String holderNameOf(UUID userId);
}
