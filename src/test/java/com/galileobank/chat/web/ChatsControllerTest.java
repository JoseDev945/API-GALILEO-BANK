package com.galileobank.chat.web;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.chat.application.ListChatsUseCase;
import com.galileobank.chat.application.ListChatsUseCase.ChatView;
import com.galileobank.chat.application.ListMessagesUseCase;
import com.galileobank.chat.application.MarkChatReadUseCase;
import com.galileobank.chat.application.SendMessageUseCase;
import com.galileobank.chat.domain.ChatErrors;
import com.galileobank.chat.domain.Message;
import com.galileobank.shared.domain.Money;
import io.micrometer.tracing.Tracer;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ChatsController.class)
// La seguridad se prueba aparte (SeguridadIntegrationTest); aquí solo importa el contrato del controlador.
@AutoConfigureMockMvc(addFilters = false)
@Import(ChatsControllerTest.RelojFijo.class)
class ChatsControllerTest {

    private static final UUID ME = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b");
    private static final UUID LUIS = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000e1");
    private static final UUID CHAT = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000c1");
    private static final Instant WHEN = Instant.parse("2026-12-06T13:05:00Z"); // 8:05 en Panamá

    @TestConfiguration
    static class RelojFijo {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-06T15:42:10Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ListChatsUseCase chats;

    @MockitoBean
    private ListMessagesUseCase messages;

    @MockitoBean
    private SendMessageUseCase send;

    @MockitoBean
    private MarkChatReadUseCase markRead;

    @MockitoBean
    private Tracer tracer;

    @Test
    void laListaTraeLosCamposDeChatSummaryDelFront() throws Exception {
        when(chats.execute(ME)).thenReturn(List.of(new ChatView(CHAT, LUIS, "Luis Pérez", "Te envió $50.00", WHEN, 2)));

        mockMvc.perform(get("/api/v1/chats").principal(ME::toString))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(CHAT.toString()))
                .andExpect(jsonPath("$[0].nombre").value("Luis Pérez"))
                .andExpect(jsonPath("$[0].iniciales").value("LP"))
                .andExpect(jsonPath("$[0].ultimo").value("Te envió $50.00"))
                .andExpect(jsonPath("$[0].hora").value("8:05"))
                .andExpect(jsonPath("$[0].noLeidos").value(2))
                .andExpect(jsonPath("$[0].contactoId").value(LUIS.toString()))
                .andExpect(jsonPath("$[0].tone").isString());
    }

    @Test
    void losMensajesDeTextoYDeTransferenciaLlevanSoloLosCamposQueLesAplican() throws Exception {
        when(messages.execute(ME, CHAT, 0, 50)).thenReturn(List.of(
                Message.transfer(UUID.randomUUID(), CHAT, LUIS, Money.of("50"), "Cuenta de ahorros •••• 4444", WHEN).withSeq(1),
                Message.text(UUID.randomUUID(), CHAT, ME, "¡Gracias!", WHEN).withSeq(2)));

        mockMvc.perform(get("/api/v1/chats/" + CHAT + "/mensajes").principal(ME::toString))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tipo").value("transferencia"))
                .andExpect(jsonPath("$[0].de").value("otro"))
                .andExpect(jsonPath("$[0].monto").value(50.0))
                .andExpect(jsonPath("$[0].cuenta").value("Cuenta de ahorros •••• 4444"))
                .andExpect(jsonPath("$[0].texto").doesNotExist())
                .andExpect(jsonPath("$[0].orden").value(1))
                .andExpect(jsonPath("$[1].tipo").value("texto"))
                .andExpect(jsonPath("$[1].de").value("yo"))
                .andExpect(jsonPath("$[1].texto").value("¡Gracias!"))
                .andExpect(jsonPath("$[1].hora").value("8:05"))
                .andExpect(jsonPath("$[1].monto").doesNotExist())
                .andExpect(jsonPath("$[1].cuenta").doesNotExist());
    }

    @Test
    void despuesYLimiteSePasanAlCasoDeUso() throws Exception {
        when(messages.execute(ME, CHAT, 7, 10)).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/chats/" + CHAT + "/mensajes").param("despues", "7").param("limite", "10")
                        .principal(ME::toString))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void enviarUsaElClienteDelTokenYDevuelve201() throws Exception {
        when(send.execute(ME, CHAT, "hola")).thenReturn(Message.text(UUID.randomUUID(), CHAT, ME, "hola", WHEN).withSeq(3));

        mockMvc.perform(post("/api/v1/chats/" + CHAT + "/mensajes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"texto\":\"hola\"}").principal(ME::toString))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.de").value("yo"))
                .andExpect(jsonPath("$.texto").value("hola"))
                .andExpect(jsonPath("$.orden").value(3));
    }

    @Test
    void textoVacioOMuyLargoEs400SinLlegarAlCasoDeUso() throws Exception {
        for (String json : List.of("{\"texto\":\"\"}", "{\"texto\":\"   \"}", "{}", "{\"texto\":\"" + "x".repeat(1001) + "\"}")) {
            mockMvc.perform(post("/api/v1/chats/" + CHAT + "/mensajes").contentType(MediaType.APPLICATION_JSON)
                            .content(json).principal(ME::toString))
                    .andExpect(status().isBadRequest());
        }
        Mockito.verifyNoInteractions(send);
    }

    @Test
    void unChatAjenoEs404ConSuCodigoEstable() throws Exception {
        when(send.execute(ME, CHAT, "hola")).thenThrow(ChatErrors.notFound());

        mockMvc.perform(post("/api/v1/chats/" + CHAT + "/mensajes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"texto\":\"hola\"}").principal(ME::toString))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CHAT_NO_ENCONTRADO"));
    }

    @Test
    void vistoResponde204() throws Exception {
        mockMvc.perform(post("/api/v1/chats/" + CHAT + "/visto").principal(ME::toString))
                .andExpect(status().isNoContent());

        Mockito.verify(markRead).execute(ME, CHAT);
    }
}
