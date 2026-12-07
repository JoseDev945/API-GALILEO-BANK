package com.galileobank.notifications.web;

import com.galileobank.notifications.application.ListNotificationsUseCase;
import com.galileobank.notifications.application.MarkAllNotificationsReadUseCase;
import com.galileobank.notifications.application.MarkNotificationReadUseCase;
import com.galileobank.notifications.application.NotificationPrefsUseCases;
import com.galileobank.shared.web.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.security.Principal;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Adaptador web de la bandeja de notificaciones y sus preferencias, del cliente autenticado. */
@RestController
@RequestMapping("/api/v1/notificaciones")
@Tag(name = "Notificaciones")
public class NotificacionesController {

    private static final String PROBLEM_JSON = "application/problem+json";

    private final ListNotificationsUseCase listNotifications;
    private final MarkNotificationReadUseCase markRead;
    private final MarkAllNotificationsReadUseCase markAllRead;
    private final NotificationPrefsUseCases prefs;
    private final Clock clock;

    public NotificacionesController(
            ListNotificationsUseCase listNotifications, MarkNotificationReadUseCase markRead,
            MarkAllNotificationsReadUseCase markAllRead, NotificationPrefsUseCases prefs, Clock clock) {
        this.listNotifications = listNotifications;
        this.markRead = markRead;
        this.markAllRead = markAllRead;
        this.prefs = prefs;
        this.clock = clock;
    }

    @GetMapping
    @Operation(summary = "Mis notificaciones",
            description = "Bandeja del cliente autenticado, de la más reciente a la más antigua, con `grupo` y `hora` en hora de Panamá.")
    @ApiResponse(responseCode = "200", description = "Lista de notificaciones (vacía si no hay)")
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public List<NotificacionResponse> listar(Principal principal) {
        return listNotifications.execute(AuthenticatedUser.idOf(principal)).stream()
                .map(n -> NotificacionResponse.from(n, clock)).toList();
    }

    @PatchMapping("/{id}/leida")
    @Operation(summary = "Marcar una notificación como leída", description = "Es idempotente: marcarla dos veces no falla.")
    @ApiResponse(responseCode = "200", description = "Notificación marcada")
    @ApiResponse(responseCode = "400", description = "Id inválido (`VALIDACION_FALLIDA`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No existe o no es tuya (`NOTIFICACION_NO_ENCONTRADA`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public NotificacionResponse marcarLeida(Principal principal, @PathVariable UUID id) {
        return NotificacionResponse.from(markRead.execute(AuthenticatedUser.idOf(principal), id), clock);
    }

    @PatchMapping("/leidas")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Marcar todas como leídas", description = "Es idempotente: si ya estaban todas leídas no pasa nada.")
    @ApiResponse(responseCode = "204", description = "Todas marcadas")
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public void marcarTodasLeidas(Principal principal) {
        markAllRead.execute(AuthenticatedUser.idOf(principal));
    }

    @GetMapping("/preferencias")
    @Operation(summary = "Mis preferencias de notificación",
            description = "Canales (`push`, `correo`, `sms`) y categorías (`movimientos`, `pagos`, `seguridad`, `promociones`). "
                    + "Si nunca las cambió se devuelven las predeterminadas.")
    @ApiResponse(responseCode = "200", description = "Preferencias")
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public PreferenciasResponse preferencias(Principal principal) {
        return PreferenciasResponse.from(prefs.get(AuthenticatedUser.idOf(principal)));
    }

    @PatchMapping("/preferencias")
    @Operation(summary = "Cambiar mis preferencias de notificación",
            description = "Cambia solo los interruptores enviados. Una categoría apagada deja de generar avisos nuevos.")
    @ApiResponse(responseCode = "200", description = "Preferencias actualizadas")
    @ApiResponse(responseCode = "400", description = "Cuerpo vacío o con valores que no son booleanos (`VALIDACION_FALLIDA`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public PreferenciasResponse actualizarPreferencias(
            Principal principal, @Valid @RequestBody ActualizarPreferenciasRequest request) {
        return PreferenciasResponse.from(prefs.update(AuthenticatedUser.idOf(principal), request.toChange()));
    }
}
