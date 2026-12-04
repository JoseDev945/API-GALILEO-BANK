package com.galileobank.support.web;

import com.galileobank.support.domain.Faq;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Pregunta frecuente.")
public record FaqResponse(
        @Schema(example = "f5") String id,
        @Schema(description = "Cuenta, Transferencias, Tarjetas o Seguridad", example = "Tarjetas") String categoria,
        @Schema(example = "¿Cómo bloqueo mi tarjeta?") String pregunta,
        String respuesta) {

    static FaqResponse from(Faq faq) {
        return new FaqResponse(faq.id(), faq.category().label(), faq.question(), faq.answer());
    }
}
