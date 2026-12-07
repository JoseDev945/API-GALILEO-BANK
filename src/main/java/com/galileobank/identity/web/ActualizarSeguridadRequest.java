package com.galileobank.identity.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.galileobank.identity.domain.SecurityChange;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;

/** Cuerpo de {@code PATCH /api/v1/seguridad}. Todos los campos son opcionales: solo se cambia lo que se envía. */
@Schema(description = "Interruptores a cambiar; los que no se envíen quedan como estaban.")
public record ActualizarSeguridadRequest(Boolean biometria, Boolean dosPasos, Boolean alertasAcceso) {

    /** Un PATCH vacío no tiene sentido; se avisa en vez de responder «ok» sin haber hecho nada. */
    @JsonIgnore
    @AssertTrue(message = "envía al menos un campo para cambiar")
    public boolean isAlgunCampo() {
        return biometria != null || dosPasos != null || alertasAcceso != null;
    }

    SecurityChange toChange() {
        return new SecurityChange(biometria, dosPasos, alertasAcceso);
    }
}
