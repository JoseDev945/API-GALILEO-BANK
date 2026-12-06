package com.galileobank.identity.web;

import com.galileobank.identity.application.CodeDispatch;
import io.swagger.v3.oas.annotations.media.Schema;

/** Respuesta al enviar un código (registro y reenvío): datos para armar la pantalla "Confirma tu correo". */
@Schema(description = "Se envió un código de verificación al correo.")
public record CodigoEnviadoResponse(
        @Schema(description = "Correo ofuscado al que se envió el código", example = "ana•••@correo.com")
        String correoOculto,
        @Schema(description = "Segundos que el código es válido", example = "600")
        long expiraEnSegundos,
        @Schema(description = "Segundos que hay que esperar antes de pedir un reenvío", example = "60")
        long reenvioEnSegundos) {

    static CodigoEnviadoResponse from(CodeDispatch dispatch) {
        return new CodigoEnviadoResponse(
                dispatch.maskedEmail(), dispatch.expiresInSeconds(), dispatch.resendInSeconds());
    }
}
