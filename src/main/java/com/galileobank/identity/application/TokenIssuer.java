package com.galileobank.identity.application;

import com.galileobank.identity.domain.User;

/**
 * Puerto de salida: emite el token de acceso de una cuenta. La aplicación no sabe si es un JWT
 * firmado, un token opaco u otra cosa; eso lo decide el adaptador.
 */
public interface TokenIssuer {

    AccessToken issue(User user);
}
