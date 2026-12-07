package com.galileobank.payments.web;

import com.galileobank.payments.application.SchedulePaymentUseCase;
import com.galileobank.payments.domain.ScheduledPayment;
import com.galileobank.shared.domain.Money;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Cuerpo de {@code POST /api/v1/pagos/programados}. El cliente sale del token, nunca del cuerpo. */
@Schema(description = "Pago de servicio a programar.")
public record ProgramarPagoRequest(
        @Schema(description = "El `id` de /pagos/categorias", example = "electricidad")
        @NotBlank @Size(max = 40) String categoriaId,
        @Schema(description = "Contrato, NIS o teléfono ante el proveedor", example = "NIS-0045123")
        @NotBlank @Size(max = ScheduledPayment.MAX_REFERENCE_LENGTH) String referencia,
        @Schema(description = "Monto en USD, con hasta 2 decimales", example = "38.75")
        @NotNull @DecimalMin(value = "0.01", message = "debe ser mayor que cero")
        @Digits(integer = 10, fraction = 2, message = "admite hasta 2 decimales") BigDecimal monto,
        @Schema(description = "Día de vencimiento (ISO-8601): desde hoy y dentro del próximo año", example = "2026-12-10")
        @NotNull LocalDate vence) {

    SchedulePaymentUseCase.Command toCommand(UUID ownerId) {
        return new SchedulePaymentUseCase.Command(ownerId, categoriaId.strip(), referencia, Money.of(monto), vence);
    }
}
