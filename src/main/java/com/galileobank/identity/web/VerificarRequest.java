package com.galileobank.identity.web;

import com.galileobank.identity.application.VerifyEmailCommand;
import com.galileobank.identity.domain.Email;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Cuerpo de {@code POST /api/v1/auth/verificar}: el correo y los 6 dígitos de la pantalla de verificación. */
@Schema(description = "Código de 6 dígitos recibido por correo.")
public record VerificarRequest(
        @Schema(example = "ana.morales@correo.com")
        @NotBlank(message = "es obligatorio") @Size(max = 120)
        @Pattern(regexp = Email.PATTERN, message = "no es un correo válido") String correo,
        @Schema(description = "Los 6 dígitos, sin espacios", example = "004821")
        @NotBlank(message = "es obligatorio")
        @Pattern(regexp = "^\\d{6}$", message = "debe tener 6 dígitos") String codigo) {

    VerifyEmailCommand toCommand() {
        return new VerifyEmailCommand(new Email(correo), codigo);
    }

    @Override
    public String toString() {
        return "VerificarRequest[codigo=***]"; // ni el código ni el correo deben llegar a un log
    }
}
