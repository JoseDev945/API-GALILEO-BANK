package com.galileobank.identity.application;

import com.galileobank.identity.domain.ContactData;
import com.galileobank.identity.domain.PersonalData;

/**
 * Datos necesarios para registrar una cuenta nueva.
 *
 * @param username usuario ya normalizado (minúsculas)
 * @param password contraseña en claro; existe solo mientras dura el caso de uso
 */
public record RegisterUserCommand(String username, String password, PersonalData personal, ContactData contact) {

    @Override
    public String toString() {
        // Evita que la contraseña termine en un log si alguien imprime el comando.
        return "RegisterUserCommand[username=" + username + ", password=***]";
    }
}
