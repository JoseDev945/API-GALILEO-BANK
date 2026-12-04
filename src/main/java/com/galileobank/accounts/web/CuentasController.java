package com.galileobank.accounts.web;

import com.galileobank.accounts.application.ListAccountsUseCase;
import com.galileobank.shared.web.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.security.Principal;
import java.util.List;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Adaptador web de los productos del cliente autenticado. */
@RestController
@RequestMapping("/api/v1/cuentas")
@Tag(name = "Cuentas")
public class CuentasController {

    private final ListAccountsUseCase listAccounts;

    public CuentasController(ListAccountsUseCase listAccounts) {
        this.listAccounts = listAccounts;
    }

    @GetMapping
    @Operation(
            summary = "Mis cuentas y tarjetas",
            description = """
                    Productos del cliente autenticado. El saldo total de la pantalla de inicio es la suma de los
                    productos que **no** tienen `esDisponible`: el monto de una tarjeta es crédito disponible.""")
    @ApiResponse(responseCode = "200", description = "Lista de productos (vacía si aún no tiene)")
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public List<CuentaResponse> listar(Principal principal) {
        return listAccounts.execute(AuthenticatedUser.idOf(principal)).stream().map(CuentaResponse::from).toList();
    }
}
