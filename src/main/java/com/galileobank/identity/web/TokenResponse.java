package com.galileobank.identity.web;

import com.galileobank.identity.application.AccessToken;
import io.swagger.v3.oas.annotations.media.Schema;

/** Respuesta del inicio de sesión: el token que el front guarda y envía en cada petición. */
@Schema(description = "Token de acceso. Se envía como `Authorization: Bearer <token>`.")
public record TokenResponse(
        @Schema(description = "JWT firmado") String token,
        @Schema(example = "Bearer") String tipo,
        @Schema(description = "Segundos hasta que el token vence", example = "3600") long expiraEnSegundos) {

    static TokenResponse from(AccessToken accessToken) {
        return new TokenResponse(accessToken.value(), "Bearer", accessToken.expiresInSeconds());
    }

    @Override
    public String toString() {
        return "TokenResponse[tipo=" + tipo + ", expiraEnSegundos=" + expiraEnSegundos + "]"; // sin el token
    }
}
