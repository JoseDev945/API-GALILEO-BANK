package com.galileobank.identity.application;

import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.VerificationCode;
import java.time.Clock;
import java.time.Instant;

/**
 * Genera un código de verificación, guarda solo su hash y lo envía al correo.
 *
 * <p>Lo comparten el registro y el reenvío: así la forma de emitir códigos vive en un solo lugar
 * (principio DRY) y un cambio, por ejemplo la longitud del código, se hace una vez.
 */
public class VerificationCodeIssuer {

    private final VerificationCodeRepository codes;
    private final VerificationEmailSender emailSender;
    private final SecretHasher hasher;
    private final CodeGenerator codeGenerator;
    private final Clock clock;
    private final VerificationPolicy policy;

    public VerificationCodeIssuer(
            VerificationCodeRepository codes,
            VerificationEmailSender emailSender,
            SecretHasher hasher,
            CodeGenerator codeGenerator,
            Clock clock,
            VerificationPolicy policy) {
        this.codes = codes;
        this.emailSender = emailSender;
        this.hasher = hasher;
        this.codeGenerator = codeGenerator;
        this.clock = clock;
        this.policy = policy;
    }

    /** Emite un código nuevo (invalida el anterior del mismo correo) y lo envía. */
    public CodeDispatch issue(Email correo) {
        Instant now = clock.instant();
        String code = codeGenerator.next();
        codes.save(VerificationCode.issue(correo, hasher.hash(code), now, policy.codeTtl()));
        emailSender.send(correo, code, policy.codeTtl());
        return dispatchResult(correo);
    }

    /** Lo que el front necesita saber tras un envío (también se usa cuando no se envía nada). */
    public CodeDispatch dispatchResult(Email correo) {
        return new CodeDispatch(correo.masked(), policy.codeTtl().toSeconds(), policy.resendCooldown().toSeconds());
    }
}
