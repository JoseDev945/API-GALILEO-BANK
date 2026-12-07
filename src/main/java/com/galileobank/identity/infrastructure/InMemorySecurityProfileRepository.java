package com.galileobank.identity.infrastructure;

import com.galileobank.identity.application.SecurityProfileRepository;
import com.galileobank.identity.domain.SecurityProfile;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/** Adaptador <b>en memoria</b> solo para desarrollo y pruebas (se pierde al reiniciar). El de SQL Server llega aparte. */
@Repository
@ConditionalOnProperty(name = "galileo.persistence", havingValue = "memory", matchIfMissing = true)
class InMemorySecurityProfileRepository implements SecurityProfileRepository {

    private final Map<UUID, SecurityProfile> profiles = new ConcurrentHashMap<>();

    @Override
    public SecurityProfile get(UUID userId) {
        return profiles.getOrDefault(userId, SecurityProfile.initial());
    }

    @Override
    public SecurityProfile update(UUID userId, UnaryOperator<SecurityProfile> change) {
        // compute es atómico por clave: si change lanza, el valor anterior se conserva.
        return profiles.compute(userId, (id, current) -> change.apply(current == null ? SecurityProfile.initial() : current));
    }
}
