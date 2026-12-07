package com.galileobank.identity.application;

import com.galileobank.identity.domain.IdentityErrors;
import java.util.Locale;
import java.util.UUID;

/**
 * Caso de uso: el nombre tal como va impreso en una tarjeta ({@code ANA MORALES}).
 *
 * <p>Es la puerta que usan otros módulos (tarjetas) para saber cómo se llama un cliente sin conocer las
 * clases internas de identidad: devuelve solo un texto, nunca el usuario ni sus datos personales completos.
 */
public class GetHolderNameUseCase {

    private final UserRepository users;

    public GetHolderNameUseCase(UserRepository users) {
        this.users = users;
    }

    public String execute(UUID userId) {
        var personal = users.findById(userId).orElseThrow(IdentityErrors::profileNotFound).personal();
        return (personal.nombres().strip() + " " + personal.apellidos().strip()).toUpperCase(Locale.ROOT);
    }
}
