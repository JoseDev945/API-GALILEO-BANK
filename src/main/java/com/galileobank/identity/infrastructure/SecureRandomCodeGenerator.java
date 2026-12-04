package com.galileobank.identity.infrastructure;

import com.galileobank.identity.application.CodeGenerator;
import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/**
 * Códigos de 6 dígitos con {@link SecureRandom} (aleatoriedad criptográfica). {@code Random}
 * normal sería predecible: quien viera unos cuantos códigos podría deducir el siguiente.
 */
@Component
class SecureRandomCodeGenerator implements CodeGenerator {

    private final SecureRandom random = new SecureRandom();

    @Override
    public String next() {
        return String.format("%06d", random.nextInt(1_000_000)); // %06d conserva ceros: "004821"
    }
}
