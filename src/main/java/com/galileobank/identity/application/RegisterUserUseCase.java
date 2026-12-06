package com.galileobank.identity.application;

import com.galileobank.identity.domain.IdentityErrors;
import com.galileobank.identity.domain.User;
import com.galileobank.shared.domain.IdGenerator;
import java.time.Clock;

/**
 * Caso de uso: registrar una cuenta nueva y enviar el código para confirmar el correo.
 *
 * <p>Orden de las operaciones (importa):
 * <ol>
 *   <li>Rechazar duplicados (usuario, correo, documento) <i>antes</i> de gastar tiempo en cifrar.</li>
 *   <li>Crear la cuenta como pendiente con {@link UserRepository#add}, que comprueba y guarda de forma
 *       atómica: ante registros simultáneos con los mismos datos solo uno tiene éxito.
 *       No puede iniciar sesión hasta confirmar el correo.</li>
 *   <li>Emitir y enviar el código de verificación.</li>
 * </ol>
 *
 * <p>NOTA para la implementación con base de datos: los pasos de guardado deben ir en una sola
 * transacción para que no quede una cuenta sin su código.
 */
public class RegisterUserUseCase {

    private final UserRepository users;
    private final SecretHasher hasher;
    private final IdGenerator ids;
    private final Clock clock;
    private final VerificationCodeIssuer codeIssuer;

    public RegisterUserUseCase(
            UserRepository users, SecretHasher hasher, IdGenerator ids, Clock clock, VerificationCodeIssuer codeIssuer) {
        this.users = users;
        this.hasher = hasher;
        this.ids = ids;
        this.clock = clock;
        this.codeIssuer = codeIssuer;
    }

    public CodeDispatch execute(RegisterUserCommand command) {
        // Salida rápida: evita gastar BCrypt si ya se sabe que está repetido. No basta por sí sola
        // (otra petición puede colarse después), por eso el guardado real es atómico (users.add).
        rejectDuplicates(command);

        User user = User.register(
                ids.next(), command.username(), hasher.hash(command.password()),
                command.personal(), command.contact(), clock.instant());
        users.add(user);

        // Solo la petición que ganó el alta emite código: así no quedan códigos huérfanos.
        return codeIssuer.issue(user.contact().correo());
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
}
