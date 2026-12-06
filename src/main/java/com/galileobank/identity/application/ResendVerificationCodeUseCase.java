package com.galileobank.identity.application;

import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.IdentityErrors;
import com.galileobank.identity.domain.UserStatus;
import com.galileobank.identity.domain.VerificationCode;
import java.time.Clock;
import java.time.Duration;

/**
 * Caso de uso: reenviar el código a una cuenta pendiente de verificar.
 *
 * <ul>
 *   <li>Respeta la espera mínima entre envíos (si no, alguien podría usar la API para llenar de
 *       correos la bandeja de otra persona).</li>
 *   <li>Si el correo no existe o la cuenta ya está activa, responde igual que si hubiera enviado
 *       el código, pero no envía nada: así no se puede averiguar qué correos están registrados.</li>
 *   <li>El código nuevo invalida el anterior y reinicia los intentos fallidos.</li>
 * </ul>
 */
public class ResendVerificationCodeUseCase {

    private final UserRepository users;
    private final VerificationCodeRepository codes;
    private final VerificationCodeIssuer codeIssuer;
    private final Clock clock;
    private final VerificationPolicy policy;

    public ResendVerificationCodeUseCase(
            UserRepository users,
            VerificationCodeRepository codes,
            VerificationCodeIssuer codeIssuer,
            Clock clock,
            VerificationPolicy policy) {
        this.users = users;
        this.codes = codes;
        this.codeIssuer = codeIssuer;
        this.clock = clock;
        this.policy = policy;
    }

    public CodeDispatch execute(Email correo) {
        boolean pending = users.findByEmail(correo)
                .map(user -> user.status() == UserStatus.PENDING_VERIFICATION)
                .orElse(false);
        if (!pending) {
            return codeIssuer.dispatchResult(correo); // misma respuesta, sin enviar nada
        }

        codes.findByEmail(correo).ifPresent(this::requireCooldownPassed);
        return codeIssuer.issue(correo);
    }

    private void requireCooldownPassed(VerificationCode previous) {
        Duration wait = previous.resendWait(clock.instant(), policy.resendCooldown());
        if (!wait.isZero()) {
            throw IdentityErrors.resendTooSoon(wait);
        }
    }
}
