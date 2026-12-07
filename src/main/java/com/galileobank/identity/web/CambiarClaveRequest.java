package com.galileobank.identity.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cuerpo de {@code POST /api/v1/seguridad/cambiar-clave}. */
@Schema(description = "Contraseña actual y la nueva.")
public record CambiarClaveRequest(
        @Schema(description = "La contraseña con la que inicias sesión hoy", accessMode = Schema.AccessMode.WRITE_ONLY)
        @NotBlank(message = "es obligatoria") @Size(max = 64, message = "no puede pasar de 64 caracteres") String actual,
        @Schema(description = "Entre 8 y 64 caracteres, distinta de la actual", accessMode = Schema.AccessMode.WRITE_ONLY)
        @NotBlank(message = "es obligatoria") @Size(min = 8, max = 64, message = "debe tener entre 8 y 64 caracteres") String nueva) {

    @Override
    public String toString() {
        return "CambiarClaveRequest[]"; // contiene contraseñas: nunca debe terminar en un log
    }
}
