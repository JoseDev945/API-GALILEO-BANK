package com.galileobank.identity.infrastructure;

import com.galileobank.identity.application.LoginAttemptPolicy;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Propiedades {@code galileo.identity.login.*}: límite de intentos de inicio de sesión por usuario.
 * Se ajustan por ambiente sin recompilar (p. ej. {@code GALILEO_IDENTITY_LOGIN_MAX_ATTEMPTS=5}).
 */
@ConfigurationProperties("galileo.identity.login")
record LoginProperties(
        @DefaultValue("5") int maxAttempts,
        @DefaultValue("15m") Duration window) {

    LoginAttemptPolicy toPolicy() {
        return new LoginAttemptPolicy(maxAttempts, window);
    }
}
