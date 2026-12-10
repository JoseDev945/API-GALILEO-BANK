package com.galileobank.chat.web;

import com.galileobank.chat.application.ListChatsUseCase;
import com.galileobank.chat.application.ListMessagesUseCase;
import com.galileobank.chat.application.MarkChatReadUseCase;
import com.galileobank.chat.application.SendMessageUseCase;
import com.galileobank.shared.web.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Adaptador web de los chats entre clientes: lista, mensajes, envío y «visto». */
@RestController
@RequestMapping("/api/v1/chats")
@Tag(name = "Chats", description = "Conversaciones entre clientes de Galileo BANK")
public class ChatsController {

    private static final String PROBLEM_JSON = "application/problem+json";

    private final ListChatsUseCase listChats;
    private final ListMessagesUseCase listMessages;
    private final SendMessageUseCase send;
    private final MarkChatReadUseCase markRead;
    private final Clock clock;

    public ChatsController(ListChatsUseCase listChats, ListMessagesUseCase listMessages, SendMessageUseCase send,
            MarkChatReadUseCase markRead, Clock clock) {
        this.listChats = listChats;
        this.listMessages = listMessages;
        this.send = send;
        this.markRead = markRead;
        this.clock = clock;
    }

    @GetMapping
    @Operation(summary = "Mis chats",
            description = """
                    Conversaciones del cliente autenticado, la de actividad más reciente primero. Una conversación
                    nace cuando se hace una transferencia entre dos clientes de Galileo BANK: **solo se puede chatear
                    con quien ya hubo una transferencia** (en cualquier sentido). La tarjeta de la transferencia es
                    el primer mensaje.""")
    @ApiResponse(responseCode = "200", description = "Lista de chats (vacía si aún no hay transferencias entre clientes)")
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public List<ChatResumenResponse> chats(Principal principal) {
        return listChats.execute(AuthenticatedUser.idOf(principal)).stream()
                .map(v -> ChatResumenResponse.from(v, clock)).toList();
    }

    @GetMapping("/{id}/mensajes")
    @Operation(summary = "Mensajes de un chat",
            description = """
                    Del más viejo al más nuevo. Sin `despues` devuelve los últimos `limite`; con `despues=N` solo los
                    posteriores al mensaje de `orden` N: así el front consulta cada pocos segundos «¿hay algo nuevo?»
                    sin descargar todo. Leerlos **no** los marca como vistos: usa `POST /{id}/visto`.""")
    @ApiResponse(responseCode = "200", description = "Mensajes (vacía si no hay nuevos)")
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No existe o no es tuyo (`CHAT_NO_ENCONTRADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public List<MensajeChatResponse> mensajes(
            Principal principal, @PathVariable UUID id,
            @Parameter(description = "Solo los mensajes con `orden` mayor que este") @RequestParam(defaultValue = "0") long despues,
            @Parameter(description = "Cuántos devolver (1 a 100)") @RequestParam(defaultValue = "50") int limite) {
        UUID user = AuthenticatedUser.idOf(principal);
        return listMessages.execute(user, id, despues, limite).stream()
                .map(m -> MensajeChatResponse.from(m, user)).toList();
    }

    @PostMapping("/{id}/mensajes")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Enviar un mensaje de texto", description = "Escribe en una conversación del cliente autenticado.")
    @ApiResponse(responseCode = "201", description = "Mensaje enviado")
    @ApiResponse(responseCode = "400", description = "Texto vacío o de más de 1000 caracteres (`VALIDACION_FALLIDA`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No existe o no es tuyo (`CHAT_NO_ENCONTRADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public MensajeChatResponse enviar(
            Principal principal, @PathVariable UUID id, @Valid @RequestBody EnviarMensajeRequest request) {
        UUID user = AuthenticatedUser.idOf(principal);
        return MensajeChatResponse.from(send.execute(user, id, request.texto()), user);
    }

    @PostMapping("/{id}/visto")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Marcar el chat como visto",
            description = "Todo lo que había hasta ahora queda visto (`noLeidos` vuelve a 0). Se puede repetir sin efecto.")
    @ApiResponse(responseCode = "204", description = "Visto")
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No existe o no es tuyo (`CHAT_NO_ENCONTRADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public void visto(Principal principal, @PathVariable UUID id) {
        markRead.execute(AuthenticatedUser.idOf(principal), id);
    }
}
