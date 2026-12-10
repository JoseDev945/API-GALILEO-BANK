package com.galileobank.transfers.web;

import com.galileobank.shared.web.AuthenticatedUser;
import com.galileobank.transfers.application.MakeTransferUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Adaptador web de las transferencias del cliente autenticado. */
@RestController
@RequestMapping("/api/v1/transferencias")
@Tag(name = "Transferencias")
public class TransferenciasController {

    private static final String PROBLEM_JSON = "application/problem+json";

    private final MakeTransferUseCase makeTransfer;

    public TransferenciasController(MakeTransferUseCase makeTransfer) {
        this.makeTransfer = makeTransfer;
    }

    @GetMapping("/comisiones")
    @Operation(summary = "Comisión de cada modo",
            description = "Para mostrar el costo en la pantalla de confirmar. Es el mismo valor que cobra `POST /transferencias`.")
    @ApiResponse(responseCode = "200", description = "Comisión de `propias`, `terceros` y `otros`")
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public ComisionesResponse comisiones() {
        return ComisionesResponse.current();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Parameter(name = "Idempotency-Key", in = ParameterIn.HEADER, required = false,
            description = "Un valor único por intento (p. ej. un UUID que el front genera al tocar el botón). Si se repite con la misma solicitud, la API devuelve la misma respuesta sin ejecutar la operación otra vez (cabecera Idempotency-Replayed: true); con otra solicitud responde 422 CLAVE_IDEMPOTENCIA_REUTILIZADA; si la primera aún se procesa, 409 OPERACION_EN_CURSO.")
    @Operation(
            summary = "Transferir",
            description = """
                    Mueve dinero desde una cuenta de depósito del cliente autenticado. El cliente sale del token. Es
                    **definitiva**: no se puede revertir. Si el saldo no alcanza para monto + comisión no se mueve nada.""")
    @ApiResponse(responseCode = "201", description = "Transferencia ejecutada; devuelve el comprobante")
    @ApiResponse(responseCode = "400", description = "Datos inválidos (`VALIDACION_FALLIDA`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = """
            Regla de negocio: `SALDO_INSUFICIENTE`, `CUENTA_ORIGEN_INVALIDA`, `DESTINO_NO_VALIDO` (el mismo error \
            para destino inexistente, no permitido o igual al origen), `LIMITE_POR_TRANSFERENCIA` o `LIMITE_DIARIO` \
            (solo a terceros y otros bancos; entre cuentas propias no hay límite).""",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public TransferenciaResponse transferir(Principal principal, @Valid @RequestBody TransferenciaRequest request) {
        return TransferenciaResponse.from(makeTransfer.execute(request.toCommand(AuthenticatedUser.idOf(principal))));
    }
}
