package com.galileobank.identity.web;

import com.galileobank.identity.application.ListDevicesUseCase.DeviceView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** Un dispositivo con sesión abierta. Los cinco primeros campos son `Device` del front; `ultimoAcceso` es extra. */
@Schema(description = "Dispositivo con sesión abierta.")
public record DispositivoResponse(
        @Schema(description = "Id de la sesión: es el que se manda a `DELETE /dispositivos/{id}`") String id,
        @Schema(description = "Navegador y sistema deducidos del dispositivo", example = "Chrome en Android") String nombre,
        @Schema(description = "Última actividad lista para mostrar", example = "Hace 2 días") String detalle,
        @Schema(description = "Es el dispositivo desde el que haces esta consulta") boolean actual,
        @Schema(description = "phone o list", example = "phone") String icon,
        @Schema(description = "Última actividad (ISO-8601, UTC)", example = "2026-12-06T15:42:10Z") Instant ultimoAcceso) {

    /** Hasta cuándo una sesión se considera «activa ahora». */
    private static final Duration ACTIVE_NOW = Duration.ofMinutes(5);

    static DispositivoResponse from(DeviceView view, Clock clock) {
        var session = view.session();
        return new DispositivoResponse(session.id().toString(), session.deviceName(), detail(session.lastSeenAt(), clock),
                view.current(), session.mobile() ? "phone" : "list", session.lastSeenAt());
    }

    private static String detail(Instant lastSeen, Clock clock) {
        if (Duration.between(lastSeen, clock.instant()).compareTo(ACTIVE_NOW) < 0) {
            return "Activo ahora";
        }
        String relative = RelativeTime.of(lastSeen, clock);
        return Character.toUpperCase(relative.charAt(0)) + relative.substring(1);
    }
}
