package com.galileobank.shared.domain;

/**
 * Base de los errores de negocio de todos los módulos.
 *
 * <p>Vive en el dominio y por eso <b>no sabe nada de HTTP</b>: solo lleva un {@code code}
 * estable (p. ej. {@code SALDO_INSUFICIENTE}) que el front puede usar para decidir qué
 * mostrar, y un mensaje legible para el usuario. La capa web (ver {@code GlobalExceptionHandler})
 * traduce cada subtipo a su código HTTP.
 */
public abstract class DomainException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String code;

    protected DomainException(String code, String message) {
        super(message);
        this.code = code;
    }

    /** Identificador estable y en MAYÚSCULAS_CON_GUION_BAJO; no cambia aunque cambie el texto. */
    public String code() {
        return code;
    }
}
