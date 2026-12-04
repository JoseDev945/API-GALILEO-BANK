package com.galileobank.identity.application;

import com.galileobank.identity.domain.Email;

/** Correo y código de 6 dígitos que el cliente escribió en la pantalla de verificación. */
public record VerifyEmailCommand(Email correo, String code) {

    @Override
    public String toString() {
        return "VerifyEmailCommand[correo=" + correo.masked() + ", code=***]";
    }
}
