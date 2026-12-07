package com.galileobank.identity.web;

import com.galileobank.identity.application.LoginCommand;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;

/**
 * Cuerpo de {@code POST /api/v1/auth/login}.
 *
 * <p>No se valida el formato del usuario ni de la clave más allá de que existan y no sean
 * enormes: un formato inválido debe dar el mismo "credenciales incorrectas" que una clave
 * equivocada, para no darle pistas a quien prueba combinaciones.
 */
@Schema(description = "Credenciales de la pantalla de inicio de sesión.")
public record LoginRequest(
        @Schema(example = "ana.morales") @NotBlank(message = "es obligatorio") @Size(max = 30, message = "es demasiado largo") String usuario,
        @Schema(example = "Contraseña-123", format = "password")
        @NotBlank(message = "es obligatorio") @Size(max = 64, message = "es demasiado larga") String clave) {

    LoginCommand toCommand(String userAgent) {
        // El usuario no distingue mayúsculas, igual que en el registro.
        return new LoginCommand(usuario.trim().toLowerCase(Locale.ROOT), clave, userAgent);
    }

    @Override
    public String toString() {
        return "LoginRequest[usuario=" + usuario + ", clave=***]";
    }
}
