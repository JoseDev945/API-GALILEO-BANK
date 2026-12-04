package com.galileobank.identity.application;

import com.galileobank.identity.domain.IdentityErrors;
import com.galileobank.identity.domain.User;
import com.galileobank.identity.domain.VerificationCode;
import com.galileobank.shared.domain.IdGenerator;
import java.time.Clock;
import java.time.Instant;

/**
 * Caso de uso: registrar una cuenta nueva y enviar el código para confirmar el correo.
 *
 * <p>Orden de las operaciones (importa):
 * <ol>
 *   <li>Rechazar duplicados (usuario, correo, documento) <i>antes</i> de gastar tiempo en cifrar.</li>
 *   <li>Crear la cuenta como pendiente: no puede iniciar sesión hasta confirmar el correo.</li>
 *   <li>Generar el código, guardar solo su hash y enviarlo por correo.</li>
 * </ol>
 *
 * <p>NOTA para la implementación con base de datos: los pasos de guardado deben ir en una sola
 * transacción para que no quede una cuenta sin su código.
 */
public class RegisterUserUseCase {

    private final UserRepository users;
    private final VerificationCodeRepository codes;
    private final VerificationEmailSender emailSender;
    private final SecretHasher hasher;
    private final CodeGenerator codeGenerator;
    private final IdGenerator ids;
    private final Clock clock;
    private final VerificationPolicy policy;

    public RegisterUserUseCase(
            UserRepository users,
            VerificationCodeRepository codes,
            VerificationEmailSender emailSender,
            SecretHasher hasher,
            CodeGenerator codeGenerator,
            IdGenerator ids,
            Clock clock,
            VerificationPolicy policy) {
        this.users = users;
        this.codes = codes;
        this.emailSender = emailSender;
        this.hasher = hasher;
        this.codeGenerator = codeGenerator;
        this.ids = ids;
        this.clock = clock;
        this.policy = policy;
    }

    public RegistrationResult execute(RegisterUserCommand command) {
        rejectDuplicates(command);

        Instant now = clock.instant();
        User user = User.register(
                ids.next(), command.username(), hasher.hash(command.password()),
                command.personal(), command.contact(), now);
        users.save(user);

        sendVerificationCode(user, now);

        return new RegistrationResult(
                user.contact().correo().masked(),
                policy.codeTtl().toSeconds(),
                policy.resendCooldown().toSeconds());
    }

    private void rejectDuplicates(RegisterUserCommand command) {
        if (users.existsByUsername(command.username())) {
            throw IdentityErrors.usernameTaken();
        }
        if (users.existsByEmail(command.contact().correo())) {
            throw IdentityErrors.emailTaken();
        }
        if (users.existsByDocument(command.personal().tipoDocumento(), command.personal().numeroDocumento())) {
            throw IdentityErrors.documentTaken();
        }
    }

    private void sendVerificationCode(User user, Instant now) {
        String code = codeGenerator.next();
        codes.save(VerificationCode.issue(user.contact().correo(), hasher.hash(code), now, policy.codeTtl()));
        emailSender.send(user.contact().correo(), code, policy.codeTtl());
    }
}
