package com.galileobank.identity.infrastructure;

import com.galileobank.identity.application.SecretHasher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Cifrado con BCrypt: lento a propósito y con sal aleatoria, de modo que dos contraseñas
 * iguales producen hashes distintos y probar millones de combinaciones sale muy caro.
 */
@Component
class BcryptSecretHasher implements SecretHasher {

    /** Costo 12 (≈250 ms por hash): equilibrio entre seguridad y tiempo de respuesta del login. */
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(12);

    @Override
    public String hash(String raw) {
        return encoder.encode(raw);
    }

    @Override
    public boolean matches(String raw, String hash) {
        return encoder.matches(raw, hash);
    }
}
