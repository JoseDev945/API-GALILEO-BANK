package com.galileobank.identity.infrastructure;

import com.galileobank.identity.application.VerificationCodeRepository;
import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.VerificationCode;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/** Adaptador en memoria de los códigos de verificación (ver {@link InMemoryUserRepository}). */
@Repository
@ConditionalOnProperty(name = "galileo.persistence", havingValue = "memory", matchIfMissing = true)
class InMemoryVerificationCodeRepository implements VerificationCodeRepository {

    private final Map<Email, VerificationCode> codes = new ConcurrentHashMap<>();

    @Override
    public void save(VerificationCode code) {
        codes.put(code.correo(), code); // un solo código vigente por correo: el nuevo reemplaza al viejo
    }

    @Override
    public Optional<VerificationCode> findByEmail(Email correo) {
        return Optional.ofNullable(codes.get(correo));
    }

    @Override
    public void delete(Email correo) {
        codes.remove(correo);
    }
}
