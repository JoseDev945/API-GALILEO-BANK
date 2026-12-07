package com.galileobank.cards.web;

import com.galileobank.cards.application.ListCardsUseCase;
import com.galileobank.cards.application.UpdateCardSettingsUseCase;
import com.galileobank.shared.web.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Adaptador web de las tarjetas del cliente autenticado. */
@RestController
@RequestMapping("/api/v1/tarjetas")
@Tag(name = "Tarjetas")
public class TarjetasController {

    private static final String PROBLEM_JSON = "application/problem+json";

    private final ListCardsUseCase listCards;
    private final UpdateCardSettingsUseCase updateSettings;

    public TarjetasController(ListCardsUseCase listCards, UpdateCardSettingsUseCase updateSettings) {
        this.listCards = listCards;
        this.updateSettings = updateSettings;
    }

    @GetMapping
    @Operation(summary = "Mis tarjetas",
            description = "Tarjetas del cliente autenticado. `limite` y `disponible` solo vienen en las de crédito.")
    @ApiResponse(responseCode = "200", description = "Lista de tarjetas (vacía si aún no tiene)")
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public List<TarjetaResponse> listar(Principal principal) {
        return listCards.execute(AuthenticatedUser.idOf(principal)).stream().map(TarjetaResponse::from).toList();
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Bloquear o configurar una tarjeta",
            description = "Cambia solo los interruptores enviados (`bloqueada`, `comprasEnLinea`, `internacional`).")
    @ApiResponse(responseCode = "200", description = "Tarjeta actualizada")
    @ApiResponse(responseCode = "400", description = "Id inválido o cuerpo vacío (`VALIDACION_FALLIDA`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "La tarjeta no existe o no es tuya (`TARJETA_NO_ENCONTRADA`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public TarjetaResponse actualizar(
            Principal principal, @PathVariable UUID id, @Valid @RequestBody ActualizarTarjetaRequest request) {
        return TarjetaResponse.from(updateSettings.execute(
                AuthenticatedUser.idOf(principal), id, request.bloqueada(), request.comprasEnLinea(),
                request.internacional()));
    }
}
