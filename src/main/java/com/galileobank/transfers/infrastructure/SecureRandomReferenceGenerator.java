package com.galileobank.transfers.infrastructure;

import com.galileobank.transfers.application.ReferenceGenerator;
import java.security.SecureRandom;

/** Referencias {@code GB} + 8 dígitos con un generador criptográfico: no son consecutivas ni adivinables. */
class SecureRandomReferenceGenerator implements ReferenceGenerator {

    private static final int BOUND = 100_000_000;

    private final SecureRandom random = new SecureRandom();

    @Override
    public String next() {
        return "GB%08d".formatted(random.nextInt(BOUND));
    }
}
