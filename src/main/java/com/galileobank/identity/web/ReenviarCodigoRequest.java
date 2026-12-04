package com.galileobank.identity.web;

import com.galileobank.identity.domain.Email;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Cuerpo de {@code POST /api/v1/auth/reenviar-codigo}. */
@Schema(description = "Correo al que se debe reenviar el código.")
public record ReenviarCodigoRequest(
        @Schema(example = "ana.morales@correo.com")
        @NotBlank(message = "es obligatorio") @Size(max = 120)
        @Pattern(regexp = Email.PATTERN, message = "no es un correo válido") String correo) {

    Email toEmail() {
        return new Email(correo);
    }

    @Override
    public String toString() {
        return "ReenviarCodigoRequest[]";
    }
}
