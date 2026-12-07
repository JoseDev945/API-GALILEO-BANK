package com.galileobank.identity.application;

import com.galileobank.identity.domain.User;
import java.util.UUID;

/**
 * Puerto de salida: emite el token de acceso de una cuenta. La aplicación no sabe si es un JWT
 * firmado, un token opaco u otra cosa; eso lo decide el adaptador.
 */
public interface TokenIssuer {

    /**
     * @param sessionId id de la sesión que el token representa; viaja en el token para poder cerrarla después
     */
    AccessToken issue(User user, UUID sessionId);
}
