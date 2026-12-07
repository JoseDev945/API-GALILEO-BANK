package com.galileobank.identity.web;

import com.galileobank.identity.application.LoginUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Adaptador web del inicio de sesión. Solo traduce HTTP al caso de uso. */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticación")
public class SesionController {

    private static final String PROBLEM_JSON = "application/problem+json";

    private final LoginUseCase login;

    public SesionController(LoginUseCase login) {
        this.login = login;
    }

    @PostMapping("/login")
    @Operation(
            summary = "Iniciar sesión",
            description = """
                    Valida usuario y contraseña y devuelve un token de acceso (JWT). Usuario inexistente y
                    contraseña incorrecta dan la misma respuesta. La cuenta debe tener el correo verificado.
                    Tras superar el máximo de intentos por usuario se responde 429 hasta que pase la espera.""")
    @ApiResponse(responseCode = "200", description = "Sesión iniciada")
    @ApiResponse(responseCode = "400", description = "Faltan datos (`VALIDACION_FALLIDA`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Usuario o contraseña incorrectos (`CREDENCIALES_INVALIDAS`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "Correo sin verificar (`CUENTA_NO_VERIFICADA`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "429",
            description = "Demasiados intentos para ese usuario (`DEMASIADOS_INTENTOS_LOGIN`); la cabecera "
                    + "`Retry-After` indica los segundos de espera",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public TokenResponse iniciarSesion(
            @Valid @RequestBody LoginRequest request,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent) {
        return TokenResponse.from(login.execute(request.toCommand(userAgent)));
    }
}
