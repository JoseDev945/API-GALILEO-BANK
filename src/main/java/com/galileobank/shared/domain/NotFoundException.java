package com.galileobank.shared.domain;

/** El recurso pedido no existe (o no pertenece al usuario). Se traduce a HTTP 404. */
public class NotFoundException extends DomainException {

    public NotFoundException(String code, String message) {
        super(code, message);
    }
}
