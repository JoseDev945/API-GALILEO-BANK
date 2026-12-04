package com.galileobank.identity.application;

import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.TipoDocumento;
import com.galileobank.identity.domain.User;

/**
 * Puerto de salida: cómo el módulo guarda y consulta cuentas. La capa de aplicación solo
 * conoce esta interfaz; la base de datos concreta (SQL Server) se implementa aparte.
 */
public interface UserRepository {

    void save(User user);

    boolean existsByUsername(String username);

    boolean existsByEmail(Email correo);

    boolean existsByDocument(TipoDocumento tipo, String numeroDocumento);
}
