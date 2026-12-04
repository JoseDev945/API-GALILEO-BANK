package com.galileobank.identity.web;

import com.galileobank.identity.application.RegisterUserUseCase;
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

    private final RegisterUserUseCase registerUser;

    public AuthController(RegisterUserUseCase registerUser) {
        this.registerUser = registerUser;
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
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409",
            description = "Usuario, correo o documento ya registrados "
                    + "(`USUARIO_YA_REGISTRADO`, `CORREO_YA_REGISTRADO`, `DOCUMENTO_YA_REGISTRADO`)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "Regla de negocio incumplida (`MENOR_DE_EDAD`)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<RegistroResponse> registrar(@Valid @RequestBody RegistroRequest request) {
        RegistroResponse body = RegistroResponse.from(registerUser.execute(request.toCommand()));
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }
}
