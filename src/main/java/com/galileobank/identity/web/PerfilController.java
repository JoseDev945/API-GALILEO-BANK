package com.galileobank.identity.web;

import com.galileobank.identity.application.GetProfileUseCase;
import com.galileobank.identity.application.UpdateContactUseCase;
import com.galileobank.shared.web.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Adaptador web del perfil del cliente autenticado. El id sale del token, no de la URL. */
@RestController
@RequestMapping("/api/v1/perfil")
@Tag(name = "Perfil")
public class PerfilController {

    private static final String PROBLEM_JSON = "application/problem+json";

    private final GetProfileUseCase getProfile;
    private final UpdateContactUseCase updateContact;

    public PerfilController(GetProfileUseCase getProfile, UpdateContactUseCase updateContact) {
        this.getProfile = getProfile;
        this.updateContact = updateContact;
    }

    @GetMapping
    @Operation(summary = "Mi perfil", description = "Datos personales y de contacto del cliente autenticado.")
    @ApiResponse(responseCode = "200", description = "Perfil")
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public PerfilResponse obtener(Principal principal) {
        return PerfilResponse.from(getProfile.execute(AuthenticatedUser.idOf(principal)));
    }

    @PatchMapping
    @Operation(
            summary = "Editar mi contacto",
            description = "Cambia correo, código de país, celular o dirección. Solo se modifican los campos enviados. "
                    + "Los datos personales no se editan desde la app.")
    @ApiResponse(responseCode = "200", description = "Perfil actualizado")
    @ApiResponse(responseCode = "400", description = "Datos inválidos o cuerpo vacío (`VALIDACION_FALLIDA`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Ese correo ya pertenece a otra cuenta (`CORREO_YA_REGISTRADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public PerfilResponse actualizar(Principal principal, @Valid @RequestBody ActualizarContactoRequest request) {
        return PerfilResponse.from(updateContact.execute(request.toCommand(AuthenticatedUser.idOf(principal))));
    }
}
