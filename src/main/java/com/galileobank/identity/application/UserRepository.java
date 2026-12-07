package com.galileobank.identity.application;

import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.TipoDocumento;
import com.galileobank.identity.domain.User;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * Puerto de salida: cómo el módulo guarda y consulta cuentas. La capa de aplicación solo
 * conoce esta interfaz; la base de datos concreta (SQL Server) se implementa aparte.
 */
public interface UserRepository {

    /** Crea la cuenta o, si ya existe (mismo id), la reemplaza con el estado nuevo. */
    void save(User user);

    Optional<User> findById(UUID id);

    /**
     * Cambia una cuenta de forma <b>atómica</b> (lectura, cambio y guardado sin que otra petición se cuele). Evita
     * que dos cambios simultáneos se pisen: sin esto, guardar la copia vieja de un cambio de contacto podría
     * devolver la contraseña anterior justo después de que el cliente la cambió.
     *
     * @throws com.galileobank.shared.domain.NotFoundException {@code PERFIL_NO_ENCONTRADO} si no existe
     */
    User update(UUID id, UnaryOperator<User> change);

    /**
     * Da de alta una cuenta <b>nueva</b> comprobando y guardando en un solo paso atómico.
     *
     * <p>Es la única garantía real de unicidad de usuario, correo y documento: la comprobación previa
     * del caso de uso (`existsBy...`) es solo una salida rápida y puede perder una carrera con otro
     * registro simultáneo. Si algún dato ya existe no se guarda nada y se lanza el mismo
     * {@link com.galileobank.shared.domain.ConflictException} que usa el caso de uso
     * (`USUARIO_YA_REGISTRADO`, `CORREO_YA_REGISTRADO` o `DOCUMENTO_YA_REGISTRADO`). El adaptador de
     * SQL Server debe apoyarse en restricciones `UNIQUE` y traducir su violación a esos errores.
     */
    void add(User user);

    Optional<User> findByEmail(Email correo);

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByEmail(Email correo);

    boolean existsByDocument(TipoDocumento tipo, String numeroDocumento);
}
