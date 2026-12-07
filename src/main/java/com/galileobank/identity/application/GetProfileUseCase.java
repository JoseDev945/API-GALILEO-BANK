package com.galileobank.identity.application;

import com.galileobank.identity.domain.IdentityErrors;
import com.galileobank.identity.domain.User;
import java.util.UUID;

/** Caso de uso: datos del cliente autenticado para la pantalla "Mi perfil". */
public class GetProfileUseCase {

    private final UserRepository users;

    public GetProfileUseCase(UserRepository users) {
        this.users = users;
    }

    public User execute(UUID userId) {
        return users.findById(userId).orElseThrow(IdentityErrors::profileNotFound);
    }
}
