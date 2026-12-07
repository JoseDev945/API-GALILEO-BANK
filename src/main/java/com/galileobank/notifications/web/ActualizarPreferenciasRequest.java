package com.galileobank.notifications.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.galileobank.notifications.domain.PrefsChange;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;

/**
 * Cuerpo de {@code PATCH /api/v1/notificaciones/preferencias}. Todos los campos son opcionales: solo se cambia lo
 * que se envía.
 */
@Schema(description = "Interruptores a cambiar; los que no se envíen quedan como estaban.")
public record ActualizarPreferenciasRequest(
        Boolean push, Boolean correo, Boolean sms, Boolean movimientos, Boolean pagos, Boolean seguridad,
        Boolean promociones) {

    /** Un PATCH vacío no tiene sentido; se avisa en vez de responder "ok" sin haber hecho nada. */
    @JsonIgnore
    @AssertTrue(message = "envía al menos un campo para cambiar")
    public boolean isAlgunCampo() {
        return push != null || correo != null || sms != null || movimientos != null || pagos != null
                || seguridad != null || promociones != null;
    }

    PrefsChange toChange() {
        return new PrefsChange(push, correo, sms, movimientos, pagos, seguridad, promociones);
    }
}
