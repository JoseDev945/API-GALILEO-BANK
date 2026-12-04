package com.galileobank.identity.application;

import com.galileobank.identity.domain.IdentityErrors;
import com.galileobank.identity.domain.User;
import com.galileobank.identity.domain.UserStatus;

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
 * </ul>
 */
public class LoginUseCase {

    private final UserRepository users;
    private final SecretHasher hasher;
    private final TokenIssuer tokens;
    /** Hash de una contraseña que nadie usa; solo sirve para gastar el mismo tiempo de cálculo. */
    private final String decoyHash;

    public LoginUseCase(UserRepository users, SecretHasher hasher, TokenIssuer tokens) {
        this.users = users;
        this.hasher = hasher;
        this.tokens = tokens;
        this.decoyHash = hasher.hash("contraseña-señuelo-sin-uso");
    }

    public AccessToken execute(LoginCommand command) {
        User user = users.findByUsername(command.username()).orElse(null);
        String hashToCheck = user == null ? decoyHash : user.passwordHash();
        boolean passwordOk = hasher.matches(command.password(), hashToCheck);

        if (user == null || !passwordOk) {
            throw IdentityErrors.invalidCredentials();
        }
        if (user.status() == UserStatus.PENDING_VERIFICATION) {
            throw IdentityErrors.accountNotVerified();
        }
        return tokens.issue(user);
    }
}
