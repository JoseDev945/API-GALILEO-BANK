package com.galileobank.identity.application;

import com.galileobank.identity.domain.DeviceInfo;
import com.galileobank.identity.domain.IdentityErrors;
import com.galileobank.identity.domain.Session;
import com.galileobank.identity.domain.User;
import com.galileobank.identity.domain.UserStatus;
import com.galileobank.shared.domain.IdGenerator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Caso de uso: iniciar sesión con usuario y contraseña.
 *
 * <ul>
 *   <li>Usuario inexistente y contraseña incorrecta dan el <b>mismo</b> error, para no revelar
 *       qué usuarios existen.</li>
 *   <li>También se compara la contraseña contra un hash falso cuando el usuario no existe: así
 *       ambos casos tardan lo mismo y el tiempo de respuesta tampoco delata al usuario.</li>
 *   <li>Solo después de acertar la contraseña se informa que la cuenta no está verificada
 *       (quien lo ve ya demostró ser el dueño).</li>
 *   <li>Cada intento se cuenta <b>antes</b> de mirar si el usuario existe o si la clave es correcta, y
 *       al pasar el máximo se responde 429 con la espera: así la fuerza bruta tiene techo y el bloqueo
 *       tampoco revela qué usuarios existen (un usuario inventado se bloquea igual).</li>
 *   <li>Cada inicio de sesión abre una <b>sesión</b> propia (el token lleva su id): así se puede cerrar ese
 *       dispositivo sin afectar a los demás.</li>
 * </ul>
 */
public class LoginUseCase {

    /** Sesiones abiertas por cliente; al pasar de ahí se cierran las de actividad más antigua. */
    public static final int MAX_SESSIONS_PER_USER = 10;

    private final UserRepository users;
    private final SecretHasher hasher;
    private final TokenIssuer tokens;
    private final LoginAttemptLimiter limiter;
    private final SessionRepository sessions;
    private final IdGenerator ids;
    private final Clock clock;
    /** Hash de una contraseña que nadie usa; solo sirve para gastar el mismo tiempo de cálculo. */
    private final String decoyHash;

    public LoginUseCase(
            UserRepository users, SecretHasher hasher, TokenIssuer tokens, LoginAttemptLimiter limiter,
            SessionRepository sessions, IdGenerator ids, Clock clock) {
        this.users = users;
        this.hasher = hasher;
        this.tokens = tokens;
        this.limiter = limiter;
        this.sessions = sessions;
        this.ids = ids;
        this.clock = clock;
        this.decoyHash = hasher.hash("contraseña-señuelo-sin-uso");
    }

    public AccessToken execute(LoginCommand command) {
        limiter.registerAttempt(command.username()).ifPresent(wait -> {
            throw IdentityErrors.tooManyLoginAttempts(wait);
        });

        User user = users.findByUsername(command.username()).orElse(null);
        String hashToCheck = user == null ? decoyHash : user.passwordHash();
        boolean passwordOk = hasher.matches(command.password(), hashToCheck);

        if (user == null || !passwordOk) {
            throw IdentityErrors.invalidCredentials();
        }
        // Clave acertada: el dueño legítimo no debe arrastrar fallos anteriores.
        limiter.reset(command.username());
        if (user.status() == UserStatus.PENDING_VERIFICATION) {
            throw IdentityErrors.accountNotVerified();
        }
        return openSession(user, DeviceInfo.fromUserAgent(command.userAgent()));
    }

    private AccessToken openSession(User user, DeviceInfo device) {
        UUID sessionId = ids.next();
        Instant now = clock.instant();
        AccessToken token = tokens.issue(user, sessionId);
        sessions.save(Session.open(sessionId, user.id(), device, now, now.plus(Duration.ofSeconds(token.expiresInSeconds()))));
        sessions.prune(user.id(), now, MAX_SESSIONS_PER_USER);
        return token;
    }
}
