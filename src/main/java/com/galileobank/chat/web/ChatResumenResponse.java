package com.galileobank.chat.web;

import com.galileobank.chat.application.ListChatsUseCase.ChatView;
import com.galileobank.shared.domain.PersonName;
import com.galileobank.shared.web.AvatarTone;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Clock;
import java.time.Instant;

/** Un chat en la lista; mismos campos que {@code ChatSummary} del front, más {@code contactoId} y {@code fecha}. */
@Schema(description = "Resumen de una conversación para la lista de chats.")
public record ChatResumenResponse(
        @Schema(description = "Id de la conversación") String id,
        @Schema(example = "Luis Pérez") String nombre,
        @Schema(example = "LP") String iniciales,
        @Schema(allowableValues = {"blue", "gold", "green", "navy"}) String tone,
        @Schema(description = "Vista previa del último mensaje", example = "Te envió $50.00") String ultimo,
        @Schema(description = "Hora si fue hoy, «Ayer» o d/M (hora de Panamá)", example = "8:05") String hora,
        @Schema(description = "Mensajes de la otra persona que aún no has visto") long noLeidos,
        @Schema(description = "Id del cliente con quien chateas; es el mismo `id` de /contactos/frecuentes")
        String contactoId,
        @Schema(description = "Instante del último mensaje (UTC, ISO-8601)") Instant fecha) {

    static ChatResumenResponse from(ChatView view, Clock clock) {
        return new ChatResumenResponse(view.conversationId().toString(), view.contactName(),
                PersonName.initials(view.contactName()), AvatarTone.of(view.contactId()), view.preview(),
                ChatTimeLabel.forList(view.lastAt(), clock), view.unread(), view.contactId().toString(), view.lastAt());
    }
}
