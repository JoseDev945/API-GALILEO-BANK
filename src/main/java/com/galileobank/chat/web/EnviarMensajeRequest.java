package com.galileobank.chat.web;

import com.galileobank.chat.domain.Message;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cuerpo de {@code POST /api/v1/chats/{id}/mensajes}. El remitente sale del token, nunca del cuerpo. */
@Schema(description = "Mensaje de texto a enviar.")
public record EnviarMensajeRequest(
        @Schema(description = "Texto del mensaje (hasta 1000 caracteres)", example = "¡Gracias por el pago!")
        @NotBlank @Size(max = Message.MAX_TEXT_LENGTH) String texto) {
}
