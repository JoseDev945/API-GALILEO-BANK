package com.galileobank.identity.web;

import com.galileobank.identity.application.RegisterUserCommand;
import com.galileobank.identity.domain.ContactData;
import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.EstadoCivil;
import com.galileobank.identity.domain.PersonalData;
import com.galileobank.identity.domain.Sexo;
import com.galileobank.identity.domain.TipoDocumento;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.Locale;

/**
 * Cuerpo de {@code POST /api/v1/auth/registro}: reúne los datos de los pasos 1 y 2 del registro
 * de la app. La confirmación de contraseña ({@code clave2}) se valida en el front y no se envía.
 */
@Schema(description = "Datos para crear una cuenta nueva. Queda pendiente hasta confirmar el correo.")
public record RegistroRequest(
        // --- Paso 1: datos personales ---
        @Schema(example = "Ana María") @NotBlank(message = Msg.REQUIRED) @Size(max = 80) String nombres,
        @Schema(example = "Morales Pérez") @NotBlank(message = Msg.REQUIRED) @Size(max = 80) String apellidos,
        @NotNull(message = Msg.REQUIRED) TipoDocumento tipoDocumento,
        @Schema(example = "8-812-1904") @NotBlank(message = Msg.REQUIRED) @Size(max = 20) String numeroDocumento,
        @Schema(description = "Formato ISO-8601 (el front convierte desde DD/MM/AAAA). Debe tener 18 años o más.",
                example = "1992-03-14")
        @NotNull(message = Msg.REQUIRED) @Past(message = "debe ser una fecha pasada") LocalDate fechaNacimiento,
        @NotNull(message = Msg.REQUIRED) Sexo sexo,
        @Schema(example = "Panameña") @NotBlank(message = Msg.REQUIRED) @Size(max = 40) String nacionalidad,
        @NotNull(message = Msg.REQUIRED) EstadoCivil estadoCivil,
        @Schema(example = "Contadora") @NotBlank(message = Msg.REQUIRED) @Size(max = 60) String ocupacion,

        // --- Paso 2: contacto y acceso ---
        @Schema(example = "ana.morales@correo.com")
        @NotBlank(message = Msg.REQUIRED) @Size(max = 120)
        @Pattern(regexp = Email.PATTERN, message = "no es un correo válido") String correo,
        @Schema(example = "+507") @NotBlank(message = Msg.REQUIRED)
        @Pattern(regexp = "^\\+\\d{1,3}$", message = "debe tener el formato +507") String codigoPais,
        @Schema(example = "6123-4567") @NotBlank(message = Msg.REQUIRED)
        @Pattern(regexp = "^[0-9\\- ]{7,15}$", message = "no es un número de celular válido") String celular,
        @Schema(example = "Panamá") @NotBlank(message = Msg.REQUIRED) @Size(max = 40) String provincia,
        @Schema(example = "San Miguelito") @NotBlank(message = Msg.REQUIRED) @Size(max = 60) String distrito,
        @Schema(example = "Calle 50, Edificio Torre Sol") @NotBlank(message = Msg.REQUIRED) @Size(max = 200) String direccion,
        @Schema(description = "Entre 4 y 30 caracteres: letras, números, punto, guion y guion bajo. No distingue mayúsculas.",
                example = "ana.morales")
        @NotBlank(message = Msg.REQUIRED)
        @Pattern(regexp = "^[A-Za-z0-9._-]{4,30}$", message = "debe tener 4 a 30 caracteres: letras, números, . _ -") String usuario,
        @Schema(description = "Entre 8 y 64 caracteres.", example = "Contraseña-Segura-123", accessMode = Schema.AccessMode.WRITE_ONLY)
        @NotBlank(message = Msg.REQUIRED) @Size(min = 8, max = 64, message = "debe tener entre 8 y 64 caracteres") String clave) {

    /** Convierte el DTO en el comando que entiende el caso de uso. */
    RegisterUserCommand toCommand() {
        PersonalData personal = new PersonalData(
                nombres.trim(), apellidos.trim(), tipoDocumento, numeroDocumento, fechaNacimiento,
                sexo, nacionalidad.trim(), estadoCivil, ocupacion.trim());
        ContactData contact = new ContactData(
                new Email(correo), codigoPais, celular.trim(), provincia.trim(), distrito.trim(), direccion.trim());
        // El usuario no distingue mayúsculas: "Ana.Morales" y "ana.morales" son la misma cuenta.
        return new RegisterUserCommand(usuario.toLowerCase(Locale.ROOT), clave, personal, contact);
    }

    @Override
    public String toString() {
        // Sin la contraseña ni datos personales: este objeto podría terminar en un log por error.
        return "RegistroRequest[usuario=" + usuario + "]";
    }

    /** Mensajes de validación compartidos. */
    static final class Msg {
        static final String REQUIRED = "es obligatorio";

        private Msg() {
        }
    }
}
