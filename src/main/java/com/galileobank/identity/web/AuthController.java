package com.galileobank.identity.web;

import com.galileobank.identity.application.RegisterUserUseCase;
import com.galileobank.identity.application.ResendVerificationCodeUseCase;
import com.galileobank.identity.application.VerifyEmailUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Adaptador web del registro y acceso. Solo traduce HTTP a casos de uso: no contiene reglas
 * de negocio (esas viven en el dominio y la capa de aplicación).
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticación", description = "Registro de clientes, verificación del correo e inicio de sesión")
public class AuthController {

    private static final String PROBLEM_JSON = "application/problem+json";

    private final RegisterUserUseCase registerUser;
    private final VerifyEmailUseCase verifyEmail;
    private final ResendVerificationCodeUseCase resendCode;

    public AuthController(
            RegisterUserUseCase registerUser, VerifyEmailUseCase verifyEmail, ResendVerificationCodeUseCase resendCode) {
        this.registerUser = registerUser;
        this.verifyEmail = verifyEmail;
        this.resendCode = resendCode;
    }

    @PostMapping("/registro")
    @Operation(
            summary = "Crear una cuenta",
            description = """
                    Registra al cliente con los datos de los pasos 1 y 2 de la app y envía un código de
                    6 dígitos a su correo. La cuenta queda **pendiente**: no puede iniciar sesión hasta
                    confirmar el correo con el código.""")
    @ApiResponse(responseCode = "201", description = "Cuenta creada y código enviado al correo")
    @ApiResponse(responseCode = "400", description = "Datos inválidos (`VALIDACION_FALLIDA`, con la lista de campos)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409",
            description = "Usuario, correo o documento ya registrados "
                    + "(`USUARIO_YA_REGISTRADO`, `CORREO_YA_REGISTRADO`, `DOCUMENTO_YA_REGISTRADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "Regla de negocio incumplida (`MENOR_DE_EDAD`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<CodigoEnviadoResponse> registrar(@Valid @RequestBody RegistroRequest request) {
        CodigoEnviadoResponse body = CodigoEnviadoResponse.from(registerUser.execute(request.toCommand()));
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    @PostMapping("/verificar")
    @Operation(
            summary = "Confirmar el correo con el código",
            description = """
                    Valida el código de 6 dígitos y activa la cuenta. Hay un máximo de intentos fallidos
                    (5 por defecto); al superarlo el código se bloquea y hay que pedir uno nuevo.
                    Si el correo no existe o ya estaba verificado, la respuesta es la misma que con un
                    código incorrecto (para no revelar qué correos están registrados).""")
    @ApiResponse(responseCode = "200", description = "Cuenta activada; ya se puede iniciar sesión")
    @ApiResponse(responseCode = "400", description = "Datos inválidos (`VALIDACION_FALLIDA`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422",
            description = "`CODIGO_INVALIDO`, `CODIGO_EXPIRADO` o `CODIGO_BLOQUEADO`",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public VerificacionResponse verificar(@Valid @RequestBody VerificarRequest request) {
        return VerificacionResponse.from(verifyEmail.execute(request.toCommand()));
    }

    @PostMapping("/reenviar-codigo")
    @Operation(
            summary = "Reenviar el código de verificación",
            description = """
                    Envía un código nuevo (el anterior deja de servir). Hay que esperar el tiempo indicado en
                    `reenvioEnSegundos` entre envíos. Si el correo no existe o ya está verificado responde igual
                    pero no envía nada, para no revelar qué correos están registrados.""")
    @ApiResponse(responseCode = "200", description = "Solicitud aceptada")
    @ApiResponse(responseCode = "400", description = "Correo inválido (`VALIDACION_FALLIDA`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "429",
            description = "Reenvío demasiado pronto (`REENVIO_MUY_PRONTO`); la cabecera `Retry-After` indica cuántos segundos esperar",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public CodigoEnviadoResponse reenviarCodigo(@Valid @RequestBody ReenviarCodigoRequest request) {
        return CodigoEnviadoResponse.from(resendCode.execute(request.toEmail()));
    }
}
