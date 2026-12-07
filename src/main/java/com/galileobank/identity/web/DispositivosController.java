package com.galileobank.identity.web;

import com.galileobank.identity.application.ListDevicesUseCase;
import com.galileobank.identity.application.LogoutUseCase;
import com.galileobank.identity.application.RevokeDeviceUseCase;
import com.galileobank.shared.web.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.security.Principal;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Dispositivos con sesión abierta del cliente autenticado y cierre de sesión. El id sale del token. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Dispositivos")
public class DispositivosController {

    private static final String PROBLEM_JSON = "application/problem+json";

    private final ListDevicesUseCase listDevices;
    private final RevokeDeviceUseCase revokeDevice;
    private final LogoutUseCase logout;
    private final Clock clock;

    public DispositivosController(
            ListDevicesUseCase listDevices, RevokeDeviceUseCase revokeDevice, LogoutUseCase logout, Clock clock) {
        this.listDevices = listDevices;
        this.revokeDevice = revokeDevice;
        this.logout = logout;
        this.clock = clock;
    }

    @GetMapping("/dispositivos")
    @Operation(summary = "Dispositivos con sesión",
            description = "Sesiones abiertas del cliente: la de este dispositivo primero (`actual`) y el resto de la más "
                    + "reciente a la más antigua. Cada inicio de sesión abre una sesión; se conservan las 10 más recientes. "
                    + "No incluye ciudad: la API no geolocaliza.")
    @ApiResponse(responseCode = "200", description = "Lista de dispositivos")
    @ApiResponse(responseCode = "401", description = "Sin token, vencido o con la sesión cerrada (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public List<DispositivoResponse> dispositivos(Principal principal) {
        return listDevices.execute(AuthenticatedUser.idOf(principal), AuthenticatedUser.sessionIdOf(principal)).stream()
                .map(v -> DispositivoResponse.from(v, clock)).toList();
    }

    @DeleteMapping("/dispositivos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cerrar la sesión de otro dispositivo",
            description = "Su token deja de valer de inmediato. Para salir de este dispositivo usa `DELETE /sesion`.")
    @ApiResponse(responseCode = "204", description = "Sesión cerrada")
    @ApiResponse(responseCode = "400", description = "Id inválido (`VALIDACION_FALLIDA`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Sin token, vencido o con la sesión cerrada (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No existe o no es tuyo (`DISPOSITIVO_NO_ENCONTRADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "Es el dispositivo actual (`DISPOSITIVO_ACTUAL`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public void cerrarDispositivo(Principal principal, @PathVariable UUID id) {
        revokeDevice.execute(AuthenticatedUser.idOf(principal), AuthenticatedUser.sessionIdOf(principal), id);
    }

    @DeleteMapping("/sesion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cerrar sesión",
            description = "Cierra la sesión de este dispositivo: su token deja de valer aunque no haya vencido. "
                    + "Es una ruta protegida (no está bajo `/auth`) porque necesita saber quién cierra.")
    @ApiResponse(responseCode = "204", description = "Sesión cerrada")
    @ApiResponse(responseCode = "401", description = "Sin token, vencido o con la sesión ya cerrada (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public void cerrarSesion(Principal principal) {
        logout.execute(AuthenticatedUser.idOf(principal), AuthenticatedUser.sessionIdOf(principal));
    }
}
