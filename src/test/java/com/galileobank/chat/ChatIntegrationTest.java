package com.galileobank.chat;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.accounts.application.AccountRepository;
import com.galileobank.accounts.domain.Account;
import com.galileobank.accounts.domain.AccountType;
import com.galileobank.identity.application.VerificationEmailSender;
import com.galileobank.identity.domain.Email;
import com.galileobank.shared.domain.Money;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Recorrido real: identity (sesión) → transfers → chat (la transferencia abre la conversación) → mensajes. */
@SpringBootTest
@AutoConfigureMockMvc
class ChatIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accounts;

    @MockitoBean
    private VerificationEmailSender emailSender;

    private static String registro(String nombres, String usuario, String documento) {
        return """
                {"nombres":"%s","apellidos":"Morales","tipoDocumento":"CEDULA","numeroDocumento":"%s",
                 "fechaNacimiento":"1992-03-14","sexo":"FEMENINO","nacionalidad":"Panameña","estadoCivil":"SOLTERO",
                 "ocupacion":"Contadora","correo":"%s@correo.com","codigoPais":"+507","celular":"6123-4567",
                 "provincia":"Panamá","distrito":"San Miguelito","direccion":"Calle 50","usuario":"%s",
                 "clave":"Contraseña-123"}""".formatted(nombres, documento, usuario, usuario);
    }

    private void json(String ruta, String cuerpo, int estadoEsperado) throws Exception {
        mockMvc.perform(post("/api/v1/auth" + ruta).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().is(estadoEsperado));
    }

    private String abrirSesion(String nombres, String usuario, String documento) throws Exception {
        json("/registro", registro(nombres, usuario, documento), 201);
        ArgumentCaptor<String> codigo = ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(eq(new Email(usuario + "@correo.com")), codigo.capture(), any());
        json("/verificar", "{\"correo\":\"%s@correo.com\",\"codigo\":\"%s\"}".formatted(usuario, codigo.getValue()), 200);
        String respuesta = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"%s\",\"clave\":\"Contraseña-123\"}".formatted(usuario)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(respuesta, "$.token");
    }

    private static UUID clienteDe(String token) {
        String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
        return UUID.fromString(JsonPath.read(payload, "$.sub"));
    }

    private Account ahorrosDe(String token) {
        return accounts.findByOwner(clienteDe(token)).stream()
                .filter(a -> a.type() == AccountType.AHORROS).findFirst().orElseThrow();
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private ResultActions chats(String token) throws Exception {
        return mockMvc.perform(get("/api/v1/chats").header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private ResultActions mensajes(String token, String chatId, String query) throws Exception {
        return mockMvc.perform(get("/api/v1/chats/" + chatId + "/mensajes" + query)
                .header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private ResultActions escribir(String token, String chatId, String texto) throws Exception {
        return mockMvc.perform(post("/api/v1/chats/" + chatId + "/mensajes").header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content("{\"texto\":\"%s\"}".formatted(texto)));
    }

    private ResultActions visto(String token, String chatId) throws Exception {
        return mockMvc.perform(post("/api/v1/chats/" + chatId + "/visto").header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private ResultActions transferir(String token, Account origen, String destino, String monto) throws Exception {
        return mockMvc.perform(post("/api/v1/transferencias").header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"modo":"terceros","origenId":"%s","destino":"%s","monto":%s,"concepto":"Pago"}"""
                        .formatted(origen.id(), destino, monto)));
    }

    @Test
    void laTransferenciaAbreElChatYLosDosConversanConLosNoLeidosAlDia() throws Exception {
        String tokenAna = abrirSesion("Ana", "chat.ana", "8-1700-1700");
        String tokenLuis = abrirSesion("Luis", "chat.luis", "8-1710-1710");
        String tokenEva = abrirSesion("Eva", "chat.eva", "8-1720-1720");
        Account deAna = ahorrosDe(tokenAna);
        Account deLuis = ahorrosDe(tokenLuis);
        accounts.update(deAna.id(), a -> a.credit(Money.of("500.00")));
        chats(tokenAna).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));

        transferir(tokenAna, deAna, deLuis.number(), "50").andExpect(status().isCreated());

        // Luis ve el chat con Ana: la tarjeta es un mensaje suyo sin leer.
        String listaLuis = chats(tokenLuis).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nombre").value("Ana Morales"))
                .andExpect(jsonPath("$[0].iniciales").value("AM"))
                .andExpect(jsonPath("$[0].ultimo").value("Te envió $50.00"))
                .andExpect(jsonPath("$[0].noLeidos").value(1))
                .andExpect(jsonPath("$[0].contactoId").value(clienteDe(tokenAna).toString()))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String chatId = JsonPath.read(listaLuis, "$[0].id");
        chats(tokenAna).andExpect(jsonPath("$[0].nombre").value("Luis Morales"))
                .andExpect(jsonPath("$[0].ultimo").value("Enviaste $50.00"))
                .andExpect(jsonPath("$[0].noLeidos").value(0))
                .andExpect(jsonPath("$[0].id").value(chatId)); // la misma conversación para los dos

        mensajes(tokenLuis, chatId, "").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].tipo").value("transferencia"))
                .andExpect(jsonPath("$[0].de").value("otro"))
                .andExpect(jsonPath("$[0].monto").value(50.0))
                .andExpect(jsonPath("$[0].cuenta").value("Cuenta de ahorros •••• " + deLuis.last4()))
                .andExpect(jsonPath("$[0].orden").value(1));
        mensajes(tokenLuis, chatId, "").andReturn(); // leer no marca como visto
        chats(tokenLuis).andExpect(jsonPath("$[0].noLeidos").value(1));

        visto(tokenLuis, chatId).andExpect(status().isNoContent());
        visto(tokenLuis, chatId).andExpect(status().isNoContent()); // repetirlo no cambia nada
        chats(tokenLuis).andExpect(jsonPath("$[0].noLeidos").value(0));

        // Luis responde; Ana ve lo nuevo con «despues» y su lista sube.
        escribir(tokenLuis, chatId, "¡Gracias por el pago!").andExpect(status().isCreated())
                .andExpect(jsonPath("$.de").value("yo")).andExpect(jsonPath("$.orden").value(2));
        chats(tokenAna).andExpect(jsonPath("$[0].ultimo").value("¡Gracias por el pago!"))
                .andExpect(jsonPath("$[0].noLeidos").value(1));
        mensajes(tokenAna, chatId, "?despues=1").andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].de").value("otro"))
                .andExpect(jsonPath("$[0].texto").value("¡Gracias por el pago!"));
        mensajes(tokenAna, chatId, "?despues=2").andExpect(jsonPath("$.length()").value(0));
        visto(tokenAna, chatId).andExpect(status().isNoContent());
        chats(tokenAna).andExpect(jsonPath("$[0].noLeidos").value(0));

        // Otra transferencia de la misma pareja sigue en el mismo chat.
        transferir(tokenAna, deAna, deLuis.number(), "10").andExpect(status().isCreated());
        chats(tokenLuis).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].noLeidos").value(1));
        mensajes(tokenLuis, chatId, "").andExpect(jsonPath("$.length()").value(3));

        // Eva no es parte: no ve ni escribe, y recibe el mismo 404 que si no existiera.
        chats(tokenEva).andExpect(jsonPath("$.length()").value(0));
        mensajes(tokenEva, chatId, "").andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("CHAT_NO_ENCONTRADO"));
        escribir(tokenEva, chatId, "hola").andExpect(status().isNotFound());
        visto(tokenEva, chatId).andExpect(status().isNotFound());
        mensajes(tokenEva, UUID.randomUUID().toString(), "").andExpect(status().isNotFound());

        // Validación.
        escribir(tokenLuis, chatId, "   ").andExpect(status().isBadRequest());
    }

    @Test
    void sinTokenNoSeVeNiSeEscribeNada() throws Exception {
        mockMvc.perform(get("/api/v1/chats")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/chats/" + UUID.randomUUID() + "/mensajes")).andExpect(status().isUnauthorized());
        // Una escritura sin token la corta CSRF con 403 antes de llegar a autenticar (ver SecurityConfig).
        mockMvc.perform(post("/api/v1/chats/" + UUID.randomUUID() + "/mensajes").contentType(MediaType.APPLICATION_JSON)
                .content("{\"texto\":\"hola\"}")).andExpect(status().isForbidden());
    }
}
