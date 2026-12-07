package com.galileobank.identity.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.galileobank.identity.application.UpdateContactCommand;
import com.galileobank.identity.domain.Email;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Cuerpo de {@code PATCH /api/v1/perfil}. Todos los campos son opcionales: solo se cambia lo que se envía.
 * Las reglas son las mismas del registro.
 */
@Schema(description = "Datos de contacto a cambiar; los que no se envíen quedan como estaban.")
public record ActualizarContactoRequest(
        @Schema(example = "ana.nueva@correo.com") @Size(max = 120)
        @Pattern(regexp = Email.PATTERN, message = "no es un correo válido") String correo,
        @Schema(example = "+507") @Pattern(regexp = "^\\+\\d{1,3}$", message = "debe tener el formato +507") String codigoPais,
        @Schema(example = "6123-4567")
        @Pattern(regexp = "^[0-9\\- ]{7,15}$", message = "no es un número de celular válido") String celular,
        @Schema(example = "Calle 50, Edificio Torre Sol") @Size(min = 1, max = 200, message = "no puede estar vacía") String direccion) {

    /** Un PATCH vacío no tiene sentido; se avisa en vez de responder "ok" sin haber hecho nada. */
    @JsonIgnore
    @AssertTrue(message = "envía al menos un campo para cambiar")
    public boolean isAlgunCampo() {
        return correo != null || codigoPais != null || celular != null || direccion != null;
    }

    UpdateContactCommand toCommand(UUID userId) {
        return new UpdateContactCommand(
                userId,
                correo == null ? null : new Email(correo),
                codigoPais,
                celular == null ? null : celular.trim(),
                direccion == null ? null : direccion.trim());
    }

    @Override
    public String toString() {
        return "ActualizarContactoRequest[]"; // contiene datos personales
    }
}
