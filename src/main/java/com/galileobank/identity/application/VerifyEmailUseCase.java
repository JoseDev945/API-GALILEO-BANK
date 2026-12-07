package com.galileobank.identity.application;

import com.galileobank.identity.domain.IdentityErrors;
import com.galileobank.identity.domain.User;
import com.galileobank.identity.domain.VerificationCode;
import com.galileobank.identity.events.UserActivated;
import com.galileobank.shared.domain.EventPublisher;
import java.time.Clock;

/**
 * Caso de uso: confirmar el correo con el código recibido y activar la cuenta.
 *
 * <p>Defensas contra adivinar el código (solo hay 1.000.000 de combinaciones):
 * <ul>
 *   <li>máximo {@code maxAttempts} intentos fallidos; después el código se bloquea;</li>
 *   <li>el código vence a los pocos minutos;</li>
 *   <li>un código solo sirve una vez: al verificar se elimina;</li>
 *   <li>el error es el mismo (texto incluido) si el correo no existe o ya estaba verificado, para no
 *       revelar qué correos están registrados;</li>
 *   <li>si no hay código pendiente igualmente se compara contra un hash señuelo, de modo que ese camino
 *       tarde lo mismo que el de "código incorrecto" y el tiempo de respuesta tampoco delate al correo
 *       (mismo patrón que {@link LoginUseCase}).</li>
 * </ul>
 *
 * <p>NOTA para la implementación con base de datos: el intento fallido se guarda <i>antes</i> de lanzar
 * el error; la transacción de este caso de uso debe declararse sin rollback para esa excepción, o el
 * contador de intentos se desharía y el límite no serviría.
 */
public class VerifyEmailUseCase {

    private final UserRepository users;
    private final VerificationCodeRepository codes;
    private final SecretHasher hasher;
    private final Clock clock;
    private final VerificationPolicy policy;
    private final EventPublisher events;
    /** Hash de un valor que nadie usa; solo sirve para gastar el mismo tiempo de cálculo que un hash real. */
    private final String decoyHash;

    public VerifyEmailUseCase(
            UserRepository users,
            VerificationCodeRepository codes,
            SecretHasher hasher,
            Clock clock,
            VerificationPolicy policy,
            EventPublisher events) {
        this.users = users;
        this.codes = codes;
        this.hasher = hasher;
        this.clock = clock;
        this.policy = policy;
        this.events = events;
        this.decoyHash = hasher.hash("codigo-señuelo-sin-uso");
    }

    /** @return la cuenta ya activada */
    public User execute(VerifyEmailCommand command) {
        VerificationCode stored = codes.findByEmail(command.correo()).orElse(null);
        if (stored == null) {
            // Sin código pendiente: se gasta la misma comparación BCrypt que si lo hubiera (H-02).
            hasher.matches(command.code(), decoyHash);
            throw IdentityErrors.invalidCode();
        }

        if (stored.isLocked(policy.maxAttempts())) {
            throw IdentityErrors.lockedCode();
        }
        if (stored.isExpiredAt(clock.instant())) {
            throw IdentityErrors.expiredCode();
        }
        if (!hasher.matches(command.code(), stored.codeHash())) {
            VerificationCode afterFailure = stored.withFailedAttempt();
            codes.save(afterFailure);
            throw IdentityErrors.invalidCode();
        }

        User user = users.findByEmail(command.correo()).orElseThrow(IdentityErrors::invalidCode);
        User active = user.activate();
        users.save(active);
        codes.delete(command.correo());
        // Se avisa al resto del sistema solo cuando la activación ya quedó guardada.
        events.publish(new UserActivated(active.id(), clock.instant()));
        return active;
    }
}
