package com.galileobank.identity.application;

import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.TipoDocumento;
import com.galileobank.identity.domain.User;
import java.util.Optional;
import java.util.UUID;

/**
 * Puerto de salida: cómo el módulo guarda y consulta cuentas. La capa de aplicación solo
 * conoce esta interfaz; la base de datos concreta (SQL Server) se implementa aparte.
 */
public interface UserRepository {

    /** Crea la cuenta o, si ya existe (mismo id), la reemplaza con el estado nuevo. */
    void save(User user);

    Optional<User> findById(UUID id);

    Optional<User> findByEmail(Email correo);

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByEmail(Email correo);

    boolean existsByDocument(TipoDocumento tipo, String numeroDocumento);
}
