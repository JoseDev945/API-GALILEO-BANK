package com.galileobank.identity.web;

import com.galileobank.identity.application.RegistrationResult;
import io.swagger.v3.oas.annotations.media.Schema;

/** Respuesta del registro: datos para armar la pantalla "Confirma tu correo". */
@Schema(description = "Cuenta creada en estado pendiente; se envió un código al correo.")
public record RegistroResponse(
        @Schema(description = "Correo ofuscado al que se envió el código", example = "ana•••@correo.com")
        String correoOculto,
        @Schema(description = "Segundos que el código es válido", example = "600")
        long expiraEnSegundos,
        @Schema(description = "Segundos que hay que esperar antes de pedir un reenvío", example = "60")
        long reenvioEnSegundos) {

    static RegistroResponse from(RegistrationResult result) {
        return new RegistroResponse(result.maskedEmail(), result.expiresInSeconds(), result.resendInSeconds());
    }
}
