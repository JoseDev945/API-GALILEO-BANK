package com.galileobank.movements.web;

import com.galileobank.movements.application.ListMovementsUseCase;
import com.galileobank.movements.domain.MovementFilter;
import com.galileobank.shared.web.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.security.Principal;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Adaptador web de los movimientos del cliente autenticado. Solo lectura. */
@RestController
@RequestMapping("/api/v1/movimientos")
@Tag(name = "Movimientos")
public class MovimientosController {

    private final ListMovementsUseCase listMovements;
    private final Clock clock;

    public MovimientosController(ListMovementsUseCase listMovements, Clock clock) {
        this.listMovements = listMovements;
        this.clock = clock;
    }

    @GetMapping
    @Operation(
            summary = "Mis movimientos",
            description = """
                    Movimientos del cliente autenticado, del más reciente al más antiguo. Cada uno trae `grupo`
                    ("Hoy", "Ayer", "1 de diciembre") ya calculado en hora de Panamá, para agrupar en pantalla.
                    `cuentaId` limita a una cuenta; `filtro` es `todos` (por defecto), `ingresos` o `gastos`.
                    Todavía sin paginación.""")
    @ApiResponse(responseCode = "200", description = "Lista de movimientos (vacía si no hay)")
    @ApiResponse(responseCode = "400", description = "`cuentaId` no es un id válido o `filtro` desconocido",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public List<MovimientoResponse> listar(
            Principal principal,
            @Parameter(description = "Solo los movimientos de esta cuenta (el `id` de /cuentas)")
            @RequestParam(required = false) UUID cuentaId,
            @Parameter(description = "todos, ingresos o gastos") @RequestParam(required = false) MovementFilter filtro) {
        return listMovements.execute(AuthenticatedUser.idOf(principal), cuentaId, filtro).stream()
                .map(m -> MovimientoResponse.from(m, clock))
                .toList();
    }
}
