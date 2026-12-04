package com.galileobank.shared.domain;

/**
 * El cliente está identificado pero no puede hacer esto (p. ej. cuenta sin verificar o bloqueada).
 * Se traduce a HTTP 403.
 */
public class ForbiddenException extends DomainException {

    public ForbiddenException(String code, String message) {
        super(code, message);
    }
}
