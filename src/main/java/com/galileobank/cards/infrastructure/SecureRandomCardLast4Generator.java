package com.galileobank.cards.infrastructure;

import com.galileobank.cards.application.CardLast4Generator;
import java.security.SecureRandom;

/** Últimos 4 dígitos al azar con un generador criptográfico. */
class SecureRandomCardLast4Generator implements CardLast4Generator {

    private static final int BOUND = 10_000;

    private final SecureRandom random = new SecureRandom();

    @Override
    public String next() {
        return "%04d".formatted(random.nextInt(BOUND));
    }
}
