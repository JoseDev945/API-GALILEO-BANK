package com.galileobank.chat.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.galileobank.chat.domain.Message;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Un mensaje; el contrato de {@code ChatMessage} del front: {@code tipo} «texto» lleva {@code texto} y
 * «transferencia» lleva {@code monto} y {@code cuenta}. Los campos que no aplican no se envían.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Mensaje de una conversación: de texto o tarjeta de una transferencia.")
public record MensajeChatResponse(
        @Schema(description = "Id del mensaje") String id,
        @Schema(description = "`yo` si lo escribiste tú, `otro` si lo escribió la otra persona", allowableValues = {"yo", "otro"}) String de,
        @Schema(description = "Hora en Panamá", example = "8:05") String hora,
        @Schema(allowableValues = {"texto", "transferencia"}) String tipo,
        @Schema(description = "Solo en `texto`") String texto,
        @Schema(description = "Solo en `transferencia`", example = "50.00") BigDecimal monto,
        @Schema(description = "Solo en `transferencia`: la cuenta destino enmascarada", example = "Cuenta de ahorros •••• 4444") String cuenta,
        @Schema(description = "Número dentro de la conversación; pásalo como `despues` para pedir solo lo nuevo") long orden,
        @Schema(description = "Instante del mensaje (UTC, ISO-8601)") Instant fecha) {

    static MensajeChatResponse from(Message m, UUID viewerId) {
        boolean text = m.kind() == Message.Kind.TEXT;
        return new MensajeChatResponse(m.id().toString(), m.senderId().equals(viewerId) ? "yo" : "otro",
                ChatTimeLabel.time(m.sentAt()), text ? "texto" : "transferencia", text ? m.text() : null,
                text ? null : m.amount().amount(), text ? null : m.accountLabel(), m.seq(), m.sentAt());
    }
}
