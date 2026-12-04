package com.galileobank.identity.domain;

import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.ConflictException;

/**
 * Catálogo de errores del módulo de identidad. Centralizar aquí los códigos y mensajes
 * evita textos repetidos y deja claro qué {@code code} puede recibir el front.
 */
public final class IdentityErrors {

    private IdentityErrors() {
    }

    public static ConflictException usernameTaken() {
        return new ConflictException("USUARIO_YA_REGISTRADO", "Ese nombre de usuario ya está en uso.");
    }

    public static ConflictException emailTaken() {
        return new ConflictException("CORREO_YA_REGISTRADO", "Ya existe una cuenta con ese correo.");
    }

    public static ConflictException documentTaken() {
        return new ConflictException("DOCUMENTO_YA_REGISTRADO", "Ya existe una cuenta con ese documento.");
    }

    public static BusinessRuleException underage() {
        return new BusinessRuleException("MENOR_DE_EDAD", "Debes tener al menos 18 años para abrir una cuenta.");
    }
}
