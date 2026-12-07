package com.galileobank.identity.application;

import com.galileobank.identity.domain.IdentityErrors;
import com.galileobank.identity.domain.User;
import com.galileobank.identity.events.PasswordChanged;
import com.galileobank.shared.domain.EventPublisher;
import java.time.Clock;
import java.util.UUID;

/**
 * Caso de uso: cambiar la contraseña estando con la sesión abierta.
 *
 * <ul>
 *   <li>Exige la contraseña <b>actual</b>: un token robado, por sí solo, no basta para quedarse con la cuenta.</li>
 *   <li>Cada intento cuenta contra un límite propio (por cliente) <b>antes</b> de comprobar la clave, igual que el
 *       inicio de sesión: quien tenga un token no puede adivinar la clave actual probando sin fin.</li>
 *   <li>Publica {@link PasswordChanged} para que el cliente reciba un aviso de seguridad.</li>
 * </ul>
 *
 * <p>Límite conocido: las sesiones ya abiertas siguen valiendo hasta que venza su token; revocarlas llega con la
 * gestión de dispositivos.
 */
public class ChangePasswordUseCase {

    private static final String LIMITER_PREFIX = "cambio-clave:";

    private final UserRepository users;
    private final SecurityProfileRepository profiles;
    private final SecretHasher hasher;
    private final LoginAttemptLimiter limiter;
    private final EventPublisher events;
    private final Clock clock;

    public ChangePasswordUseCase(
            UserRepository users, SecurityProfileRepository profiles, SecretHasher hasher, LoginAttemptLimiter limiter,
            EventPublisher events, Clock clock) {
        this.users = users;
        this.profiles = profiles;
        this.hasher = hasher;
        this.limiter = limiter;
        this.events = events;
        this.clock = clock;
    }

    public void execute(UUID userId, String currentPassword, String newPassword) {
        String limiterKey = LIMITER_PREFIX + userId;
        limiter.registerAttempt(limiterKey).ifPresent(wait -> {
            throw IdentityErrors.tooManyPasswordAttempts(wait);
        });
        User user = users.findById(userId).orElseThrow(IdentityErrors::profileNotFound);
        if (!hasher.matches(currentPassword, user.passwordHash())) {
            throw IdentityErrors.wrongCurrentPassword();
        }
        if (currentPassword.equals(newPassword)) {
            throw IdentityErrors.samePassword();
        }
        // Atómico para que un cambio de contacto simultáneo no devuelva la clave vieja al guardar su copia.
        String newHash = hasher.hash(newPassword);
        users.update(userId, u -> u.withPasswordHash(newHash));
        var now = clock.instant();
        profiles.update(userId, profile -> profile.passwordChangedAt(now));
        limiter.reset(limiterKey);
        events.publish(new PasswordChanged(userId, now));
    }
}
