package com.galileobank.payments.web;

import com.galileobank.payments.application.CancelScheduledPaymentUseCase;
import com.galileobank.payments.application.ListPaymentCategoriesUseCase;
import com.galileobank.payments.application.ListPaymentHistoryUseCase;
import com.galileobank.payments.application.ListUpcomingPaymentsUseCase;
import com.galileobank.payments.application.PayScheduledPaymentUseCase;
import com.galileobank.payments.application.SchedulePaymentUseCase;
import com.galileobank.shared.web.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.security.Principal;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Adaptador web de la pantalla «Pagos»: categorías y pagos programados del cliente autenticado. */
@RestController
@RequestMapping("/api/v1/pagos")
@Tag(name = "Pagos", description = "Categorías de servicios y pagos programados")
public class PagosController {

    private static final String PROBLEM_JSON = "application/problem+json";

    private final ListPaymentCategoriesUseCase listCategories;
    private final ListUpcomingPaymentsUseCase listUpcoming;
    private final SchedulePaymentUseCase schedule;
    private final CancelScheduledPaymentUseCase cancel;
    private final PayScheduledPaymentUseCase pay;
    private final ListPaymentHistoryUseCase history;
    private final Clock clock;

    public PagosController(
            ListPaymentCategoriesUseCase listCategories, ListUpcomingPaymentsUseCase listUpcoming,
            SchedulePaymentUseCase schedule, CancelScheduledPaymentUseCase cancel, PayScheduledPaymentUseCase pay,
            ListPaymentHistoryUseCase history, Clock clock) {
        this.listCategories = listCategories;
        this.listUpcoming = listUpcoming;
        this.schedule = schedule;
        this.cancel = cancel;
        this.pay = pay;
        this.history = history;
        this.clock = clock;
    }

    @GetMapping("/categorias")
    @Operation(summary = "Categorías de pago", description = "Cuadrícula de la pantalla «Pagos», en el orden en que se muestra.")
    @ApiResponse(responseCode = "200", description = "Lista de categorías")
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public List<CategoriaPagoResponse> categorias() {
        return listCategories.execute().stream().map(CategoriaPagoResponse::from).toList();
    }

    @GetMapping("/proximos")
    @Operation(summary = "Próximos pagos",
            description = "Pagos programados del cliente autenticado, del que vence primero al que vence después. "
                    + "Los ya vencidos aparecen primero con «Venció el…».")
    @ApiResponse(responseCode = "200", description = "Lista de pagos (vacía si no hay)")
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public List<PagoProximoResponse> proximos(Principal principal) {
        return listUpcoming.execute(AuthenticatedUser.idOf(principal)).stream()
                .map(p -> PagoProximoResponse.from(p, clock)).toList();
    }

    @GetMapping("/historial")
    @Operation(summary = "Historial de pagos",
            description = "Pagos de servicios ya cobrados del cliente autenticado, el más reciente primero. "
                    + "Complementa «Próximos pagos»: aquí está lo que ya se pagó.")
    @ApiResponse(responseCode = "200", description = "Lista de comprobantes (vacía si no ha pagado nada)")
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public List<PagoRealizadoResponse> historial(
            Principal principal,
            @Parameter(description = "Cuántos devolver (1 a 100)") @RequestParam(defaultValue = "50") int limite) {
        return history.execute(AuthenticatedUser.idOf(principal), limite).stream()
                .map(PagoRealizadoResponse::from).toList();
    }

    @PostMapping("/programados")
    @ResponseStatus(HttpStatus.CREATED)
    @Parameter(name = "Idempotency-Key", in = ParameterIn.HEADER, required = false,
            description = "Un valor único por intento (p. ej. un UUID que el front genera al tocar el botón). Si se repite con la misma solicitud, la API devuelve la misma respuesta sin ejecutar la operación otra vez (cabecera Idempotency-Replayed: true); con otra solicitud responde 422 CLAVE_IDEMPOTENCIA_REUTILIZADA; si la primera aún se procesa, 409 OPERACION_EN_CURSO.")
    @Operation(summary = "Programar un pago",
            description = "Deja registrado un pago de servicio con su vencimiento. **No mueve dinero**: solo lo agrega a «Próximos pagos».")
    @ApiResponse(responseCode = "201", description = "Pago programado")
    @ApiResponse(responseCode = "400", description = "Datos inválidos (`VALIDACION_FALLIDA`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "Regla de negocio: `CATEGORIA_NO_VALIDA`, `FECHA_VENCIMIENTO_INVALIDA` "
            + "o `LIMITE_PAGOS_PROGRAMADOS`",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public PagoProximoResponse programar(Principal principal, @Valid @RequestBody ProgramarPagoRequest request) {
        return PagoProximoResponse.from(schedule.execute(request.toCommand(AuthenticatedUser.idOf(principal))), clock);
    }

    @DeleteMapping("/programados/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cancelar un pago programado")
    @ApiResponse(responseCode = "204", description = "Pago cancelado")
    @ApiResponse(responseCode = "400", description = "Id inválido (`VALIDACION_FALLIDA`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No existe o no es tuyo (`PAGO_NO_ENCONTRADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public void cancelar(Principal principal, @PathVariable UUID id) {
        cancel.execute(AuthenticatedUser.idOf(principal), id);
    }

    @PostMapping("/programados/{id}/pagar")
    @Parameter(name = "Idempotency-Key", in = ParameterIn.HEADER, required = false,
            description = "Un valor único por intento (p. ej. un UUID que el front genera al tocar el botón). Si se repite con la misma solicitud, la API devuelve la misma respuesta sin ejecutar la operación otra vez (cabecera Idempotency-Replayed: true); con otra solicitud responde 422 CLAVE_IDEMPOTENCIA_REUTILIZADA; si la primera aún se procesa, 409 OPERACION_EN_CURSO.")
    @Operation(summary = "Pagar un pago programado",
            description = """
                    Cobra el pago de una cuenta de depósito del cliente autenticado y lo asienta en sus movimientos.
                    Es **definitivo**. Si el saldo no alcanza no se cobra nada y el pago sigue en «Próximos pagos».
                    Si se toca dos veces, solo se cobra una: la otra responde `404`.""")
    @ApiResponse(responseCode = "200", description = "Pago cobrado; devuelve el comprobante")
    @ApiResponse(responseCode = "400", description = "Datos inválidos (`VALIDACION_FALLIDA`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No existe, no es tuyo o ya se cobró (`PAGO_NO_ENCONTRADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "Regla de negocio: `SALDO_INSUFICIENTE` o `CUENTA_ORIGEN_INVALIDA`",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public PagoRealizadoResponse pagar(
            Principal principal, @PathVariable UUID id, @Valid @RequestBody PagarPagoRequest request) {
        return PagoRealizadoResponse.from(pay.execute(AuthenticatedUser.idOf(principal), id, request.accountId()));
    }
}
