package com.galileobank.identity.application;

/**
 * Credenciales de la pantalla de inicio de sesión.
 *
 * @param userAgent cabecera {@code User-Agent} del dispositivo (puede ser nula); solo sirve para ponerle un nombre
 *                  a la sesión en la lista de dispositivos
 */
public record LoginCommand(String username, String password, String userAgent) {

    public LoginCommand(String username, String password) {
        this(username, password, null);
    }

    @Override
    public String toString() {
        return "LoginCommand[username=" + username + ", password=***]"; // la clave nunca va a un log
    }
}
