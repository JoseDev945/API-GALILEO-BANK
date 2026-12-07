package com.galileobank.notifications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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

/**
 * Recorrido real entre módulos: una transferencia asienta movimientos (movements), que publican un evento al que
 * reacciona la bandeja (notifications). Como todavía no hay depósitos, la cuenta se fondea por el puerto.
 */
@SpringBootTest
@AutoConfigureMockMvc
class NotificacionesIntegrationTest {

    private static final String URL = "/api/v1/notificaciones";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accounts;

    @MockitoBean
    private VerificationEmailSender emailSender;

    private static String registro(String usuario, String documento) {
        return """
                {"nombres":"Ana","apellidos":"Morales","tipoDocumento":"CEDULA","numeroDocumento":"%s",
                 "fechaNacimiento":"1992-03-14","sexo":"FEMENINO","nacionalidad":"Panameña","estadoCivil":"SOLTERO",
                 "ocupacion":"Contadora","correo":"%s@correo.com","codigoPais":"+507","celular":"6123-4567",
                 "provincia":"Panamá","distrito":"San Miguelito","direccion":"Calle 50","usuario":"%s",
                 "clave":"Contraseña-123"}""".formatted(documento, usuario, usuario);
    }

    private void json(String ruta, String cuerpo, int estadoEsperado) throws Exception {
        mockMvc.perform(post("/api/v1/auth" + ruta).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().is(estadoEsperado));
    }

    /** Registra, verifica el correo e inicia sesión; devuelve el token. */
    private String abrirSesion(String usuario, String documento) throws Exception {
        json("/registro", registro(usuario, documento), 201);
        ArgumentCaptor<String> codigo = ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(eq(new Email(usuario + "@correo.com")), codigo.capture(), any());
        json("/verificar", "{\"correo\":\"%s@correo.com\",\"codigo\":\"%s\"}".formatted(usuario, codigo.getValue()), 200);
        String respuesta = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"%s\",\"clave\":\"Contraseña-123\"}".formatted(usuario)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(respuesta, "$.token");
    }

    private Account ahorrosDe(String token) {
        String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
        UUID cliente = UUID.fromString(JsonPath.read(payload, "$.sub"));
        return accounts.findByOwner(cliente).stream()
                .filter(a -> a.type() == AccountType.AHORROS).findFirst().orElseThrow();
    }

    private void transferir(String token, Account origen, Account destino, String monto) throws Exception {
        mockMvc.perform(post("/api/v1/transferencias").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"modo":"terceros","origenId":"%s","destino":"%s","monto":%s,"concepto":"Prueba"}"""
                                .formatted(origen.id(), destino.number(), monto)))
                .andExpect(status().isCreated());
    }

    private ResultActions bandeja(String token) throws Exception {
        return mockMvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions cambiar(String token, String ruta, String cuerpo) throws Exception {
        return mockMvc.perform(patch(URL + ruta).header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    @Test
    void unaTransferenciaAvisaAlQueEnviaYAlQueRecibeYCadaQuienVeSoloLoSuyo() throws Exception {
        String tokenAna = abrirSesion("notif.ana", "8-1040-1040");
        String tokenLuis = abrirSesion("notif.luis", "8-1050-1050");
        Account deAna = ahorrosDe(tokenAna);
        Account deLuis = ahorrosDe(tokenLuis);
        accounts.update(deAna.id(), a -> a.credit(Money.of("500.00")));

        bandeja(tokenAna).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));

        transferir(tokenAna, deAna, deLuis, "120.50");

        bandeja(tokenAna).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].tipo").value("movimiento"))
                .andExpect(jsonPath("$[0].titulo").value("Cargo en tu cuenta"))
                .andExpect(jsonPath("$[0].detalle").value(org.hamcrest.Matchers.endsWith("· −$120.50")))
                .andExpect(jsonPath("$[0].grupo").value("Hoy"))
                .andExpect(jsonPath("$[0].leida").value(false));
        bandeja(tokenLuis).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].titulo").value("Dinero recibido"))
                .andExpect(jsonPath("$[0].detalle").value("Transferencia recibida · +$120.50"));
    }

    @Test
    void marcarLeidaEsIdempotenteYUnaAjenaOInexistenteDaElMismo404() throws Exception {
        String tokenAna = abrirSesion("notif.dueno", "8-1060-1060");
        String tokenLuis = abrirSesion("notif.otro", "8-1070-1070");
        Account deAna = ahorrosDe(tokenAna);
        accounts.update(deAna.id(), a -> a.credit(Money.of("100.00")));
        transferir(tokenAna, deAna, ahorrosDe(tokenLuis), "10.00");
        String id = JsonPath.read(bandeja(tokenAna).andReturn().getResponse().getContentAsString(), "$[0].id");

        cambiar(tokenAna, "/" + id + "/leida", "").andExpect(status().isOk()).andExpect(jsonPath("$.leida").value(true));
        cambiar(tokenAna, "/" + id + "/leida", "").andExpect(status().isOk()).andExpect(jsonPath("$.leida").value(true));

        String ajena = cambiar(tokenLuis, "/" + id + "/leida", "")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOTIFICACION_NO_ENCONTRADA"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String inexistente = cambiar(tokenLuis, "/" + UUID.randomUUID() + "/leida", "")
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        // No se puede distinguir "no es tuya" de "no existe".
        assertThat((String) JsonPath.read(ajena, "$.detail")).isEqualTo(JsonPath.read(inexistente, "$.detail"));
        bandeja(tokenLuis).andExpect(jsonPath("$[0].leida").value(false)); // la de Luis no se tocó
    }

    @Test
    void marcarTodasLeidasEsIdempotente() throws Exception {
        String tokenAna = abrirSesion("notif.todas", "8-1080-1080");
        String tokenLuis = abrirSesion("notif.todas2", "8-1090-1090");
        Account deAna = ahorrosDe(tokenAna);
        accounts.update(deAna.id(), a -> a.credit(Money.of("100.00")));
        transferir(tokenAna, deAna, ahorrosDe(tokenLuis), "10.00");
        transferir(tokenAna, deAna, ahorrosDe(tokenLuis), "5.00");

        cambiar(tokenAna, "/leidas", "").andExpect(status().isNoContent());
        cambiar(tokenAna, "/leidas", "").andExpect(status().isNoContent());

        bandeja(tokenAna).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].leida").value(true)).andExpect(jsonPath("$[1].leida").value(true));
        bandeja(tokenLuis).andExpect(jsonPath("$[0].leida").value(false)); // las de otro siguen igual
    }

    @Test
    void conLaCategoriaMovimientosApagadaNoLlegaAvisoNuevo() throws Exception {
        String tokenAna = abrirSesion("notif.apaga", "8-1100-1100");
        String tokenLuis = abrirSesion("notif.recibe", "8-1110-1110");
        Account deAna = ahorrosDe(tokenAna);
        accounts.update(deAna.id(), a -> a.credit(Money.of("100.00")));

        mockMvc.perform(get(URL + "/preferencias").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenLuis))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.movimientos").value(true))
                .andExpect(jsonPath("$.sms").value(false));
        cambiar(tokenLuis, "/preferencias", "{\"movimientos\":false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.movimientos").value(false))
                .andExpect(jsonPath("$.push").value(true)); // lo no enviado no cambia

        transferir(tokenAna, deAna, ahorrosDe(tokenLuis), "10.00");

        bandeja(tokenLuis).andExpect(jsonPath("$.length()").value(0));
        bandeja(tokenAna).andExpect(jsonPath("$.length()").value(1)); // las preferencias son por cliente
    }

    @Test
    void sinTokenNoSeVeNiSeCambiaNada() throws Exception {
        mockMvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(URL + "/preferencias")).andExpect(status().isUnauthorized());
        // Una escritura sin token la corta CSRF con 403 antes de llegar a autenticar (ver SecurityConfig).
        mockMvc.perform(patch(URL + "/leidas")).andExpect(status().isForbidden());
    }
}
