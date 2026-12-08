package com.galileobank.identity.infrastructure.sqlserver;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.SecondaryTable;
import jakarta.persistence.SecondaryTables;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import org.hibernate.annotations.DynamicUpdate;

/**
 * Una cuenta de la API repartida en las tres tablas de la base: {@code idn.Customer} (identidad),
 * {@code idn.CustomerContact} (contacto) e {@code idn.UserLogin} (credenciales), todas 1:1 por {@code CustomerId}.
 *
 * <p><b>Por qué una sola entidad con tablas secundarias:</b> así el modelo de la API ({@code User}) sigue siendo una
 * unidad y Hibernate se encarga de los joins y del orden de los INSERT.
 *
 * <p><b>{@code @DynamicUpdate}:</b> solo se actualizan las columnas que cambiaron. Es obligatorio, no una
 * optimización: la base da permisos {@code UPDATE} por <i>columna</i> (mínimo privilegio) y un UPDATE que nombre una
 * columna no autorizada fallaría aunque su valor no cambie.
 *
 * <p>Las fechas son {@link LocalDateTime} en UTC porque las columnas son {@code DATETIME2} (sin zona horaria).
 * No se mapean {@code RowVer}, las columnas del historial temporal ni los contadores de intentos: la base les pone
 * su valor por defecto.
 */
@Entity
@DynamicUpdate
@Table(schema = "idn", name = "Customer")
@SecondaryTables({
    @SecondaryTable(schema = "idn", name = "CustomerContact", pkJoinColumns = @PrimaryKeyJoinColumn(name = "CustomerId")),
    @SecondaryTable(schema = "idn", name = "UserLogin", pkJoinColumns = @PrimaryKeyJoinColumn(name = "CustomerId"))
})
class CustomerRecord {

    private static final String CONTACT = "CustomerContact";
    private static final String LOGIN = "UserLogin";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "CustomerId")
    Long customerId;

    /** Id que ve la API ({@code sub} del JWT): el número interno nunca sale, para que no se pueda enumerar. */
    @Column(name = "PublicId", nullable = false, updatable = false)
    UUID publicId;

    @Column(name = "FirstNames", nullable = false)
    String firstNames;

    @Column(name = "LastNames", nullable = false)
    String lastNames;

    @Column(name = "DocumentTypeId", nullable = false)
    short documentTypeId;

    @Column(name = "DocumentNumber", nullable = false)
    String documentNumber;

    @Column(name = "BirthDate", nullable = false)
    LocalDate birthDate;

    @Column(name = "SexId", nullable = false)
    short sexId;

    @Column(name = "NationalityCountryId", nullable = false)
    short nationalityCountryId;

    @Column(name = "MaritalStatusId", nullable = false)
    short maritalStatusId;

    @Column(name = "Occupation", nullable = false)
    String occupation;

    /** {@code PENDING}, {@code ACTIVE}, {@code SUSPENDED} o {@code CLOSED}. */
    @Column(name = "Status", nullable = false)
    String status;

    @Column(name = "CreatedAtUtc", nullable = false, updatable = false)
    LocalDateTime createdAtUtc;

    // --- idn.CustomerContact -------------------------------------------------------------------------------

    @Column(table = CONTACT, name = "Email", nullable = false)
    String email;

    @Column(table = CONTACT, name = "EmailVerifiedAtUtc")
    LocalDateTime emailVerifiedAtUtc;

    @Column(table = CONTACT, name = "PhoneCountryCode", nullable = false)
    String phoneCountryCode;

    /** Solo dígitos (la base lo exige); el guion de «6123-4567» es de presentación. */
    @Column(table = CONTACT, name = "PhoneNumber", nullable = false)
    String phoneNumber;

    @Column(table = CONTACT, name = "ProvinceId", nullable = false)
    short provinceId;

    @Column(table = CONTACT, name = "District", nullable = false)
    String district;

    @Column(table = CONTACT, name = "AddressLine", nullable = false)
    String addressLine;

    // --- idn.UserLogin -------------------------------------------------------------------------------------

    @Column(table = LOGIN, name = "Username", nullable = false)
    String username;

    @Column(table = LOGIN, name = "PasswordHash", nullable = false)
    String passwordHash;

    @Column(table = LOGIN, name = "PasswordChangedAtUtc", nullable = false)
    LocalDateTime passwordChangedAtUtc;
}
