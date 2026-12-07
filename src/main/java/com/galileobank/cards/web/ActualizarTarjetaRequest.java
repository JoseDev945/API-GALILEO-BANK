package com.galileobank.cards.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;

/**
 * Cuerpo de {@code PATCH /api/v1/tarjetas/{id}}. Todos los campos son opcionales: solo se cambia lo que se envía.
 */
@Schema(description = "Interruptores a cambiar; los que no se envíen quedan como estaban.")
public record ActualizarTarjetaRequest(
        @Schema(description = "Bloquear (true) o desbloquear (false) la tarjeta") Boolean bloqueada,
        @Schema(description = "Permitir o no las compras por internet") Boolean comprasEnLinea,
        @Schema(description = "Permitir o no las compras en el extranjero") Boolean internacional) {

    /** Un PATCH vacío no tiene sentido; se avisa en vez de responder "ok" sin haber hecho nada. */
    @JsonIgnore
    @AssertTrue(message = "envía al menos un campo para cambiar")
    public boolean isAlgunCampo() {
        return bloqueada != null || comprasEnLinea != null || internacional != null;
    }
}
