package com.galileobank.shared.domain;

/**
 * La operación choca con el estado actual (p. ej. el correo o el usuario ya están registrados).
 * Se traduce a HTTP 409.
 */
public class ConflictException extends DomainException {

    private static final long serialVersionUID = 1L;

    public ConflictException(String code, String message) {
        super(code, message);
    }
}
