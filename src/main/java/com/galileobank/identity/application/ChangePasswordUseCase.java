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
 *   <li>Al cambiarla se <b>cierran las demás sesiones</b>: si alguien más tenía abierta la cuenta, deja de tenerla.
 *       Solo sobrevive la de este dispositivo.</li>
 *   <li>Publica {@link PasswordChanged} para que el cliente reciba un aviso de seguridad.</li>
 * </ul>
 */
public class ChangePasswordUseCase {

    private static final String LIMITER_PREFIX = "cambio-clave:";

    private final UserRepository users;
    private final SecurityProfileRepository profiles;
    private final SessionRepository sessions;
    private final SecretHasher hasher;
    private final LoginAttemptLimiter limiter;
    private final EventPublisher events;
    private final Clock clock;

    public ChangePasswordUseCase(
            UserRepository users, SecurityProfileRepository profiles, SessionRepository sessions, SecretHasher hasher,
            LoginAttemptLimiter limiter, EventPublisher events, Clock clock) {
        this.users = users;
        this.profiles = profiles;
        this.sessions = sessions;
        this.hasher = hasher;
        this.limiter = limiter;
        this.events = events;
        this.clock = clock;
    }

    /** @param currentSessionId la sesión de este dispositivo: es la única que sigue abierta después */
    public void execute(UUID userId, UUID currentSessionId, String currentPassword, String newPassword) {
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
        sessions.removeAllExcept(userId, currentSessionId);
        limiter.reset(limiterKey);
        events.publish(new PasswordChanged(userId, now));
    }
}
