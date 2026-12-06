package com.galileobank.shared.domain;

/**
 * El cliente no pudo identificarse (credenciales incorrectas, token ausente o vencido).
 * Se traduce a HTTP 401.
 */
public class UnauthorizedException extends DomainException {

    private static final long serialVersionUID = 1L;

    public UnauthorizedException(String code, String message) {
        super(code, message);
    }
}
