package com.galileobank.notifications.web;

import com.galileobank.notifications.domain.NotificationPrefs;
import io.swagger.v3.oas.annotations.media.Schema;

/** Preferencias de notificación, con los nombres del front. */
@Schema(description = "Canales y categorías de notificación.")
public record PreferenciasResponse(
        @Schema(description = "Canal: notificaciones push") boolean push,
        @Schema(description = "Canal: correo") boolean correo,
        @Schema(description = "Canal: SMS") boolean sms,
        @Schema(description = "Categoría: movimientos") boolean movimientos,
        @Schema(description = "Categoría: pagos") boolean pagos,
        @Schema(description = "Categoría: seguridad") boolean seguridad,
        @Schema(description = "Categoría: promociones") boolean promociones) {

    static PreferenciasResponse from(NotificationPrefs prefs) {
        return new PreferenciasResponse(prefs.push(), prefs.email(), prefs.sms(), prefs.movements(),
                prefs.payments(), prefs.security(), prefs.promotions());
    }
}
