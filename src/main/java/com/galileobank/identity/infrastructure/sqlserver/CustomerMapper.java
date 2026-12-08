package com.galileobank.identity.infrastructure.sqlserver;

import com.galileobank.identity.domain.ContactData;
import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.EstadoCivil;
import com.galileobank.identity.domain.IdentityErrors;
import com.galileobank.identity.domain.PersonalData;
import com.galileobank.identity.domain.Sexo;
import com.galileobank.identity.domain.TipoDocumento;
import com.galileobank.identity.domain.User;
import com.galileobank.identity.domain.UserStatus;
import java.text.Normalizer;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/**
 * Traduce entre el {@link User} de la API y las filas de la base. Es lógica pura (sin Spring ni base de datos), por
 * eso se prueba con pruebas unitarias.
 *
 * <p>Los ids de los catálogos pequeños ({@code ref.DocumentType}, {@code ref.Sex}, {@code ref.MaritalStatus}) son los
 * que siembra la migración V001 del dueño; una prueba contra la base real comprueba que siguen siendo esos.
 * Las provincias sí se leen de la base ({@link Provinces}).
 */
final class CustomerMapper {

    /** {@code ref.Country}: hoy solo existe Panamá. */
    private static final short COUNTRY_PANAMA = 1;
    private static final String NATIONALITY_PANAMA = "Panameña";
    static final String PENDING = "PENDING";
    static final String ACTIVE = "ACTIVE";
    /** Largo mínimo de un celular que la base acepta ({@code CK_CustomerContact_Phone}). */
    private static final int MIN_PHONE_DIGITS = 6;

    private final Provinces provinces;
    private final Clock clock;

    CustomerMapper(Provinces provinces, Clock clock) {
        this.provinces = provinces;
        this.clock = clock;
    }

    User toUser(CustomerRecord r) {
        PersonalData personal = new PersonalData(
                r.firstNames, r.lastNames, documentType(r.documentTypeId), r.documentNumber, r.birthDate,
                sex(r.sexId), NATIONALITY_PANAMA, maritalStatus(r.maritalStatusId), r.occupation);
        ContactData contact = new ContactData(
                new Email(r.email), r.phoneCountryCode, displayPhone(r.phoneNumber),
                provinces.nameOf(r.provinceId), r.district, r.addressLine);
        return new User(r.publicId, r.username, r.passwordHash, personal, contact, status(r.status), instant(r.createdAtUtc));
    }

    CustomerRecord toNewRecord(User user) {
        CustomerRecord r = new CustomerRecord();
        r.publicId = user.id();
        r.createdAtUtc = utc(user.createdAt());
        r.passwordChangedAtUtc = r.createdAtUtc;
        copyInto(r, user);
        return r;
    }

    /** Vuelca la cuenta sobre la fila existente; Hibernate solo escribe las columnas que de verdad cambian. */
    void copyInto(CustomerRecord r, User user) {
        PersonalData p = user.personal();
        r.firstNames = p.nombres();
        r.lastNames = p.apellidos();
        r.documentTypeId = documentTypeId(p.tipoDocumento());
        r.documentNumber = p.numeroDocumento();
        r.birthDate = p.fechaNacimiento();
        r.sexId = sexId(p.sexo());
        r.nationalityCountryId = countryId(p.nacionalidad());
        r.maritalStatusId = maritalStatusId(p.estadoCivil());
        r.occupation = p.ocupacion();
        r.status = user.status() == UserStatus.ACTIVE ? ACTIVE : PENDING;

        ContactData c = user.contact();
        r.email = c.correo().value();
        r.phoneCountryCode = c.codigoPais();
        r.phoneNumber = digitsOf(c.celular());
        r.provinceId = provinces.idOf(c.provincia());
        r.district = c.distrito();
        r.addressLine = c.direccion();
        // Confirmar el correo = la cuenta pasó a activa. Se anota cuándo, una sola vez.
        if (user.status() == UserStatus.ACTIVE && r.emailVerifiedAtUtc == null) {
            r.emailVerifiedAtUtc = utc(clock.instant());
        }

        r.username = user.username();
        if (!user.passwordHash().equals(r.passwordHash)) {
            // Solo si el hash cambió: «último cambio de clave» de la pantalla Seguridad.
            if (r.passwordHash != null) {
                r.passwordChangedAtUtc = utc(clock.instant());
            }
            r.passwordHash = user.passwordHash();
        }
    }

    // --- catálogos -------------------------------------------------------------------------------------------

    static short documentTypeId(TipoDocumento t) {
        return (short) (t == TipoDocumento.CEDULA ? 1 : 2);
    }

    private static TipoDocumento documentType(short id) {
        return id == 1 ? TipoDocumento.CEDULA : TipoDocumento.PASAPORTE;
    }

    private static short sexId(Sexo s) {
        return (short) (s == Sexo.FEMENINO ? 1 : 2);
    }

    private static Sexo sex(short id) {
        return id == 1 ? Sexo.FEMENINO : Sexo.MASCULINO;
    }

    private static short maritalStatusId(EstadoCivil e) {
        return (short) switch (e) {
            case SOLTERO -> 1;
            case CASADO -> 2;
            case OTRO -> 3;
        };
    }

    private static EstadoCivil maritalStatus(short id) {
        return switch (id) {
            case 1 -> EstadoCivil.SOLTERO;
            case 2 -> EstadoCivil.CASADO;
            default -> EstadoCivil.OTRO;
        };
    }

    /** La base solo tiene Panamá. Se acepta «Panameña», «panamena», «Panamá»… y cualquier otra se rechaza. */
    private static short countryId(String nationality) {
        String n = Normalizer.normalize(nationality.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
        if (n.equals("panamena") || n.equals("panameno") || n.equals("panama")) {
            return COUNTRY_PANAMA;
        }
        throw IdentityErrors.unsupportedNationality();
    }

    private static UserStatus status(String status) {
        return switch (status) {
            case PENDING -> UserStatus.PENDING_VERIFICATION;
            case ACTIVE -> UserStatus.ACTIVE;
            // El repositorio nunca debería traer cuentas suspendidas o cerradas: no se inventa un estado.
            default -> throw new IllegalStateException("Estado de cliente sin equivalente en la API: " + status);
        };
    }

    // --- teléfono y fechas ------------------------------------------------------------------------------------

    private static String digitsOf(String phone) {
        String digits = phone.replaceAll("\\D", "");
        if (digits.length() < MIN_PHONE_DIGITS) {
            throw IdentityErrors.invalidPhone();
        }
        return digits;
    }

    /** Los celulares de 8 dígitos se muestran como el front los escribe: {@code 6123-4567}. */
    private static String displayPhone(String digits) {
        return digits.length() == 8 ? digits.substring(0, 4) + "-" + digits.substring(4) : digits;
    }

    private static LocalDateTime utc(Instant instant) {
        // La columna es DATETIME2(3): se corta a milisegundos para que lo guardado sea igual a lo leído.
        return LocalDateTime.ofInstant(instant.truncatedTo(ChronoUnit.MILLIS), ZoneOffset.UTC);
    }

    private static Instant instant(LocalDateTime utc) {
        return utc.toInstant(ZoneOffset.UTC);
    }
}
