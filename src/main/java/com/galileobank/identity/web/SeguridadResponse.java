package com.galileobank.identity.web;

import com.galileobank.identity.application.GetSecurityUseCase;
import com.galileobank.identity.domain.SecuritySettings;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Clock;
import java.time.Instant;

/** Pantalla «Seguridad». Los tres interruptores son `SecuritySettings` del front; el resto es extra. */
@Schema(description = "Ajustes de seguridad del cliente.")
public record SeguridadResponse(
        @Schema(description = "Ingresar con huella (lo resuelve el teléfono; la API solo lo recuerda)") boolean biometria,
        @Schema(description = "Verificación en dos pasos. Hoy solo se guarda: el inicio de sesión todavía no la exige") boolean dosPasos,
        @Schema(description = "Avisar de cada nuevo inicio de sesión") boolean alertasAcceso,
        @Schema(description = "Cuándo se cambió la clave por última vez (la fecha de alta si nunca)", example = "2026-12-06T15:42:10Z")
        Instant ultimoCambioClave,
        @Schema(description = "El mismo dato listo para mostrar", example = "hace 3 meses") String ultimoCambioClaveTexto) {

    static SeguridadResponse from(SecuritySettings settings, Instant passwordChangedAt, Clock clock) {
        return new SeguridadResponse(settings.biometria(), settings.dosPasos(), settings.alertasAcceso(),
                passwordChangedAt, RelativeTime.of(passwordChangedAt, clock));
    }

    static SeguridadResponse from(GetSecurityUseCase.View view, Clock clock) {
        return from(view.settings(), view.passwordChangedAt(), clock);
    }
}
