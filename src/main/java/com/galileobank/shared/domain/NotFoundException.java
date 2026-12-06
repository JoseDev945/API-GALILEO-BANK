package com.galileobank.shared.domain;

/** El recurso pedido no existe (o no pertenece al usuario). Se traduce a HTTP 404. */
public class NotFoundException extends DomainException {

    private static final long serialVersionUID = 1L;

    public NotFoundException(String code, String message) {
        super(code, message);
    }
}
