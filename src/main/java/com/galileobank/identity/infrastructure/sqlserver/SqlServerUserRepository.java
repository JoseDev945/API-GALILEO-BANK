package com.galileobank.identity.infrastructure.sqlserver;

import com.galileobank.identity.application.UserRepository;
import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.IdentityErrors;
import com.galileobank.identity.domain.TipoDocumento;
import com.galileobank.identity.domain.User;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptador de {@link UserRepository} para <b>SQL Server</b> (perfil {@code sqlserver}) con JPA/Hibernate.
 *
 * <p>El esquema es del dueño de la base (viene en su imagen Docker); este adaptador no crea ni altera tablas.
 * La API debe conectarse con un usuario de {@code rol_app_auth}, que es quien tiene permiso sobre login y registro.
 *
 * <p><b>Unicidad:</b> la garantía real son las restricciones de la base ({@code UQ_UserLogin_Username},
 * {@code UX_Customer_Document_Open}, {@code UX_CustomerContact_Email_Verified}); la comprobación previa es solo una
 * salida rápida, y si dos registros simultáneos pasan por ella la violación se traduce a los mismos errores
 * {@code 409} que usa el resto de la API. Ojo: la base solo exige correo único entre los <i>verificados</i>, así que
 * dos registros simultáneos con el mismo correo sin verificar pueden coexistir; la comprobación previa los evita en
 * el caso normal.
 *
 * <p>Limitación conocida (siguiente tarea): editar el contacto desde la app lo hace en la base el rol
 * {@code rol_app_customer} bajo seguridad por filas, no {@code rol_app_auth}; este adaptador solo cubre registro,
 * verificación de correo, login y cambio de contraseña.
 */
@Repository
@Profile("sqlserver")
@Transactional
class SqlServerUserRepository implements UserRepository {

    private final CustomerJpaRepository customers;
    private final ProvinceJpaRepository provinceRows;
    private final Clock clock;
    /** El catálogo se lee la primera vez que se necesita, no al arrancar (así la API levanta aunque la base tarde). */
    private volatile CustomerMapper mapper;

    SqlServerUserRepository(CustomerJpaRepository customers, ProvinceJpaRepository provinceRows, Clock clock) {
        this.customers = customers;
        this.provinceRows = provinceRows;
        this.clock = clock;
    }

    private CustomerMapper mapper() {
        CustomerMapper current = mapper;
        if (current == null) {
            current = new CustomerMapper(new Provinces(provinceRows.findAll()), clock);
            mapper = current;
        }
        return current;
    }

    @Override
    public void save(User user) {
        Optional<CustomerRecord> existing = customers.findOpenByPublicId(user.id());
        if (existing.isPresent()) {
            mapper().copyInto(existing.get(), user);
            customers.save(existing.get());
        } else {
            customers.save(mapper().toNewRecord(user));
        }
    }

    @Override
    public Optional<User> findById(UUID id) {
        return customers.findOpenByPublicId(id).map(mapper()::toUser);
    }

    @Override
    public User update(UUID id, UnaryOperator<User> change) {
        // Bloquea la fila: dos cambios simultáneos se ejecutan uno tras otro y el segundo ve el resultado del primero.
        CustomerRecord record = customers.findOpenByPublicIdForUpdate(id).orElseThrow(IdentityErrors::profileNotFound);
        User updated = change.apply(mapper().toUser(record));
        mapper().copyInto(record, updated);
        customers.saveAndFlush(record);
        return updated;
    }

    @Override
    public void add(User user) {
        if (existsByUsername(user.username())) {
            throw IdentityErrors.usernameTaken();
        }
        if (existsByEmail(user.contact().correo())) {
            throw IdentityErrors.emailTaken();
        }
        if (existsByDocument(user.personal().tipoDocumento(), user.personal().numeroDocumento())) {
            throw IdentityErrors.documentTaken();
        }
        try {
            customers.saveAndFlush(mapper().toNewRecord(user));
        } catch (DataIntegrityViolationException e) {
            throw translate(e);
        }
    }

    @Override
    public Optional<User> findByEmail(Email correo) {
        return customers.findOpenByEmail(correo.value()).stream().findFirst().map(mapper()::toUser);
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return customers.findOpenByUsername(username).map(mapper()::toUser);
    }

    @Override
    public boolean existsByUsername(String username) {
        return customers.existsByUsername(username);
    }

    @Override
    public boolean existsByEmail(Email correo) {
        return customers.existsOpenByEmail(correo.value());
    }

    @Override
    public boolean existsByDocument(TipoDocumento tipo, String numeroDocumento) {
        return customers.existsOpenByDocument(CustomerMapper.documentTypeId(tipo), numeroDocumento);
    }

    /** Convierte la violación de una restricción UNIQUE en el error de negocio equivalente (409). */
    static RuntimeException translate(DataIntegrityViolationException e) {
        String message = String.valueOf(e.getMostSpecificCause().getMessage());
        if (message.contains("UQ_UserLogin_Username")) {
            return IdentityErrors.usernameTaken();
        }
        if (message.contains("UX_CustomerContact_Email_Verified")) {
            return IdentityErrors.emailTaken();
        }
        if (message.contains("UX_Customer_Document_Open")) {
            return IdentityErrors.documentTaken();
        }
        return e;
    }
}
