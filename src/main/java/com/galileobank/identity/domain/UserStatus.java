package com.galileobank.identity.domain;

/** Ciclo de vida de una cuenta de acceso. */
public enum UserStatus {
    /** Registrada pero con el correo sin confirmar: todavía no puede iniciar sesión. */
    PENDING_VERIFICATION,
    /** Correo confirmado: la cuenta está operativa. */
    ACTIVE
}
