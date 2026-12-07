package com.galileobank.identity.web;

import com.galileobank.identity.application.ChangePasswordUseCase;
import com.galileobank.identity.application.GetSecurityUseCase;
import com.galileobank.identity.application.UpdateSecuritySettingsUseCase;
import com.galileobank.shared.web.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.security.Principal;
import java.time.Clock;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Adaptador web de la pantalla «Seguridad» del cliente autenticado. El id sale del token. */
@RestController
@RequestMapping("/api/v1/seguridad")
@Tag(name = "Seguridad")
public class SeguridadController {

    private static final String PROBLEM_JSON = "application/problem+json";

    private final GetSecurityUseCase getSecurity;
    private final UpdateSecuritySettingsUseCase updateSettings;
    private final ChangePasswordUseCase changePassword;
    private final Clock clock;

    public SeguridadController(
            GetSecurityUseCase getSecurity, UpdateSecuritySettingsUseCase updateSettings,
            ChangePasswordUseCase changePassword, Clock clock) {
        this.getSecurity = getSecurity;
        this.updateSettings = updateSettings;
        this.changePassword = changePassword;
        this.clock = clock;
    }

    @GetMapping
    @Operation(summary = "Mis ajustes de seguridad",
            description = "Interruptores y último cambio de contraseña del cliente autenticado.")
    @ApiResponse(responseCode = "200", description = "Ajustes")
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public SeguridadResponse obtener(Principal principal) {
        return SeguridadResponse.from(getSecurity.execute(AuthenticatedUser.idOf(principal)), clock);
    }

    @PatchMapping
    @Operation(summary = "Cambiar mis ajustes de seguridad",
            description = "Cambia solo los interruptores enviados (`biometria`, `dosPasos`, `alertasAcceso`). "
                    + "`dosPasos` hoy solo se guarda: el inicio de sesión todavía no la exige.")
    @ApiResponse(responseCode = "200", description = "Ajustes actualizados")
    @ApiResponse(responseCode = "400", description = "Cuerpo vacío o con valores que no son booleanos (`VALIDACION_FALLIDA`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public SeguridadResponse actualizar(Principal principal, @Valid @RequestBody ActualizarSeguridadRequest request) {
        var userId = AuthenticatedUser.idOf(principal);
        var settings = updateSettings.execute(userId, request.toChange());
        // Se vuelve a leer para devolver también la fecha del último cambio de clave.
        return SeguridadResponse.from(settings, getSecurity.execute(userId).passwordChangedAt(), clock);
    }

    @PostMapping("/cambiar-clave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cambiar mi contraseña",
            description = """
                    Exige la contraseña actual. Los intentos fallidos tienen un límite por cliente. Al cambiarla se \
                    cierran las sesiones de los demás dispositivos; la de este sigue abierta.""")
    @ApiResponse(responseCode = "204", description = "Contraseña cambiada")
    @ApiResponse(responseCode = "400", description = "Datos inválidos (`VALIDACION_FALLIDA`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "`CLAVE_ACTUAL_INCORRECTA` o `CLAVE_NUEVA_IGUAL`",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "429",
            description = "Demasiados intentos (`DEMASIADOS_INTENTOS_CLAVE`); `Retry-After` indica la espera",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public void cambiarClave(Principal principal, @Valid @RequestBody CambiarClaveRequest request) {
        changePassword.execute(AuthenticatedUser.idOf(principal), AuthenticatedUser.sessionIdOf(principal),
                request.actual(), request.nueva());
    }
}
