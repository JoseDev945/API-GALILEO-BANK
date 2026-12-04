package com.galileobank.identity.application;

import com.galileobank.identity.domain.VerificationCode;

/** Puerto de salida: almacenamiento de los códigos de verificación pendientes. */
public interface VerificationCodeRepository {

    /** Guarda el código; si el correo ya tenía uno, lo reemplaza (solo vale el más reciente). */
    void save(VerificationCode code);
}
