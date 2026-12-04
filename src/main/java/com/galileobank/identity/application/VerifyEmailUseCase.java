package com.galileobank.identity.application;

import com.galileobank.identity.domain.IdentityErrors;
import com.galileobank.identity.domain.User;
import com.galileobank.identity.domain.VerificationCode;
import java.time.Clock;

/**
 * Caso de uso: confirmar el correo con el código recibido y activar la cuenta.
 *
 * <p>Defensas contra adivinar el código (solo hay 1.000.000 de combinaciones):
 * <ul>
 *   <li>máximo {@code maxAttempts} intentos fallidos; después el código se bloquea;</li>
 *   <li>el código vence a los pocos minutos;</li>
 *   <li>un código solo sirve una vez: al verificar se elimina;</li>
 *   <li>el error es el mismo si el correo no existe o ya estaba verificado, para no revelar qué correos
 *       están registrados.</li>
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

    public VerifyEmailUseCase(
            UserRepository users,
            VerificationCodeRepository codes,
            SecretHasher hasher,
            Clock clock,
            VerificationPolicy policy) {
        this.users = users;
        this.codes = codes;
        this.hasher = hasher;
        this.clock = clock;
        this.policy = policy;
    }

    /** @return la cuenta ya activada */
    public User execute(VerifyEmailCommand command) {
        VerificationCode stored = codes.findByEmail(command.correo())
                .orElseThrow(() -> IdentityErrors.invalidCode(0));

        if (stored.isLocked(policy.maxAttempts())) {
            throw IdentityErrors.lockedCode();
        }
        if (stored.isExpiredAt(clock.instant())) {
            throw IdentityErrors.expiredCode();
        }
        if (!hasher.matches(command.code(), stored.codeHash())) {
            VerificationCode afterFailure = stored.withFailedAttempt();
            codes.save(afterFailure);
            throw IdentityErrors.invalidCode(policy.maxAttempts() - afterFailure.attempts());
        }

        User user = users.findByEmail(command.correo()).orElseThrow(() -> IdentityErrors.invalidCode(0));
        User active = user.activate();
        users.save(active);
        codes.delete(command.correo());
        return active;
    }
}
