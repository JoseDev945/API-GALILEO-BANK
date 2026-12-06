package com.galileobank.accounts.infrastructure;

import com.galileobank.accounts.application.AccountNumberGenerator;
import java.security.SecureRandom;

/**
 * Números de 10 dígitos con un generador criptográfico: no son consecutivos, así que conocer el
 * número de una cuenta no permite adivinar el de otra. El primer dígito nunca es 0.
 */
class SecureRandomAccountNumberGenerator implements AccountNumberGenerator {

    private final SecureRandom random = new SecureRandom();

    @Override
    public String next() {
        long number = 1_000_000_000L + (long) (random.nextDouble() * 9_000_000_000L);
        return Long.toString(number);
    }
}
