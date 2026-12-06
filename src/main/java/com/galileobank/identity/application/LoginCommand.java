package com.galileobank.identity.application;

/** Credenciales de la pantalla de inicio de sesión. */
public record LoginCommand(String username, String password) {

    @Override
    public String toString() {
        return "LoginCommand[username=" + username + ", password=***]"; // la clave nunca va a un log
    }
}
