package com.galileobank.notifications.web;

import com.galileobank.notifications.domain.Notification;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Clock;
import java.time.Instant;

/** Aviso de la bandeja. Los siete primeros campos son el contrato del front; {@code fecha} es extra. */
@Schema(description = "Notificación de la bandeja del cliente.")
public record NotificacionResponse(
        @Schema(description = "Id de la notificación") String id,
        @Schema(description = "movimiento, pago, seguridad o promo", example = "movimiento") String tipo,
        @Schema(example = "Dinero recibido") String titulo,
        @Schema(example = "Transferencia recibida · +$1,250.00") String detalle,
        @Schema(description = "Hora en Panamá", example = "10:42") String hora,
        @Schema(description = "Etiqueta para agrupar: Hoy, Ayer, el día de la semana o «1 de diciembre»", example = "Hoy") String grupo,
        @Schema(description = "Si el cliente ya la leyó") boolean leida,
        @Schema(description = "Instante exacto en UTC (ISO-8601)", example = "2026-12-06T15:42:10Z") Instant fecha) {

    static NotificacionResponse from(Notification notification, Clock clock) {
        return new NotificacionResponse(
                notification.id().toString(),
                notification.type().code(),
                notification.title(),
                notification.detail(),
                GroupLabel.time(notification.createdAt()),
                GroupLabel.of(notification.createdAt(), clock),
                notification.read(),
                notification.createdAt());
    }
}
