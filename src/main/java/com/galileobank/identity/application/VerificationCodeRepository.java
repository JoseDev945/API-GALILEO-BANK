package com.galileobank.identity.application;

import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.VerificationCode;
import java.util.Optional;

/** Puerto de salida: almacenamiento de los códigos de verificación pendientes. */
public interface VerificationCodeRepository {

    /** Guarda el código; si el correo ya tenía uno, lo reemplaza (solo vale el más reciente). */
    void save(VerificationCode code);

    Optional<VerificationCode> findByEmail(Email correo);

    /** Elimina el código del correo (se usa al verificar con éxito: un código sirve una sola vez). */
    void delete(Email correo);
}
