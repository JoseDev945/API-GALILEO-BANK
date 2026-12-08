package com.galileobank.identity.infrastructure;

import com.galileobank.identity.application.UserRepository;
import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.IdentityErrors;
import com.galileobank.identity.domain.TipoDocumento;
import com.galileobank.identity.domain.User;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

/**
 * Adaptador de persistencia <b>en memoria</b>, solo para desarrollo y pruebas: los datos se
 * pierden al reiniciar. Se activa con {@code galileo.persistence=memory} (valor por defecto).
 *
 * <p>El adaptador real para SQL Server es {@code SqlServerUserRepository} (perfil {@code sqlserver}); esta clase
 * se desactiva cuando ese perfil está activo. Al ser un puerto, la lógica de negocio no cambia.
 */
@Repository
@Profile("!sqlserver") // con el perfil sqlserver lo reemplaza SqlServerUserRepository
@ConditionalOnProperty(name = "galileo.persistence", havingValue = "memory", matchIfMissing = true)
class InMemoryUserRepository implements UserRepository {

    private final Map<UUID, User> users = new ConcurrentHashMap<>();
    /** Candado del alta: comprobar y guardar deben ocurrir juntos para que no haya duplicados (H-04). */
    private final Object registrationLock = new Object();

    @Override
    public void save(User user) {
        users.put(user.id(), user);
    }

    @Override
    public Optional<User> findById(UUID id) {
        return Optional.ofNullable(users.get(id));
    }

    @Override
    public User update(UUID id, UnaryOperator<User> change) {
        // computeIfPresent es atómico por clave: si change lanza, el valor anterior se conserva.
        User updated = users.computeIfPresent(id, (key, current) -> change.apply(current));
        if (updated == null) {
            throw IdentityErrors.profileNotFound();
        }
        return updated;
    }

    @Override
    public void add(User user) {
        synchronized (registrationLock) {
            if (existsByUsername(user.username())) {
                throw IdentityErrors.usernameTaken();
            }
            if (existsByEmail(user.contact().correo())) {
                throw IdentityErrors.emailTaken();
            }
            if (existsByDocument(user.personal().tipoDocumento(), user.personal().numeroDocumento())) {
                throw IdentityErrors.documentTaken();
            }
            users.put(user.id(), user);
        }
    }

    @Override
    public Optional<User> findByEmail(Email correo) {
        return users.values().stream().filter(u -> u.contact().correo().equals(correo)).findFirst();
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return users.values().stream().filter(u -> u.username().equals(username)).findFirst();
    }

    @Override
    public boolean existsByUsername(String username) {
        return users.values().stream().anyMatch(u -> u.username().equals(username));
    }

    @Override
    public boolean existsByEmail(Email correo) {
        return users.values().stream().anyMatch(u -> u.contact().correo().equals(correo));
    }

    @Override
    public boolean existsByDocument(TipoDocumento tipo, String numeroDocumento) {
        return users.values().stream().anyMatch(u ->
                u.personal().tipoDocumento() == tipo && u.personal().numeroDocumento().equals(numeroDocumento));
    }
}
