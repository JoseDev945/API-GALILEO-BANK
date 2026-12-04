package com.galileobank.identity.web;

import com.galileobank.identity.domain.User;
import io.swagger.v3.oas.annotations.media.Schema;

/** Respuesta de la verificación: la cuenta ya está activa y el cliente puede iniciar sesión. */
@Schema(description = "Correo confirmado: la cuenta quedó activa.")
public record VerificacionResponse(
        @Schema(example = "ana.morales") String usuario,
        @Schema(description = "Estado de la cuenta", example = "ACTIVA") String estado) {

    static VerificacionResponse from(User user) {
        return new VerificacionResponse(user.username(), "ACTIVA");
    }
}
