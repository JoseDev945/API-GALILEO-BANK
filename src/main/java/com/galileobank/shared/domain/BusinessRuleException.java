package com.galileobank.shared.domain;

/**
 * La petición está bien formada pero viola una regla de negocio (saldo insuficiente,
 * tarjeta bloqueada, monto fuera de límites…). Se traduce a HTTP 422.
 */
public class BusinessRuleException extends DomainException {

    private static final long serialVersionUID = 1L;

    public BusinessRuleException(String code, String message) {
        super(code, message);
    }
}
