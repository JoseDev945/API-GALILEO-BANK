package com.galileobank.contacts;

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

/** Recorrido real: transferencias (transfers) → contactos frecuentes (contacts), con el nombre que da identity. */
@SpringBootTest
@AutoConfigureMockMvc
class ContactosIntegrationTest {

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

    private Account ahorrosDe(String token) {
        String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
        UUID id = UUID.fromString(JsonPath.read(payload, "$.sub"));
        return accounts.findByOwner(id).stream().filter(a -> a.type() == AccountType.AHORROS).findFirst().orElseThrow();
    }

    private ResultActions transferir(String token, String modo, Account origen, String destino, String monto)
            throws Exception {
        return mockMvc.perform(post("/api/v1/transferencias").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"modo":"%s","origenId":"%s","destino":"%s","monto":%s,"concepto":"Pago"}"""
                        .formatted(modo, origen.id(), destino, monto)));
    }

    private ResultActions frecuentes(String token) throws Exception {
        return mockMvc.perform(get("/api/v1/contactos/frecuentes").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    @Test
    void losContactosSalenDeLasTransferenciasATercerosOrdenadosPorFrecuencia() throws Exception {
        String tokenAna = abrirSesion("Ana", "contacto.ana", "8-1600-1600");
        String tokenLuis = abrirSesion("Luis", "contacto.luis", "8-1610-1610");
        String tokenEva = abrirSesion("Eva", "contacto.eva", "8-1620-1620");
        Account deAna = ahorrosDe(tokenAna);
        Account deLuis = ahorrosDe(tokenLuis);
        Account deEva = ahorrosDe(tokenEva);
        accounts.update(deAna.id(), a -> a.credit(Money.of("500.00")));
        frecuentes(tokenAna).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));

        transferir(tokenAna, "terceros", deAna, deEva.number(), "10").andExpect(status().isCreated());
        transferir(tokenAna, "terceros", deAna, deLuis.number(), "10").andExpect(status().isCreated());
        transferir(tokenAna, "terceros", deAna, deLuis.number(), "10").andExpect(status().isCreated());
        transferir(tokenAna, "otros", deAna, "Banco Ejemplo", "10").andExpect(status().isCreated()); // no cuenta
        transferir(tokenAna, "propias", deAna, ahorrosDe(tokenAna).id().toString(), "10"); // no cuenta, sea cual sea el resultado

        frecuentes(tokenAna).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].nombre").value("Luis Morales"))
                .andExpect(jsonPath("$[0].iniciales").value("LM"))
                .andExpect(jsonPath("$[1].nombre").value("Eva Morales"));
        // Quien recibió no se llena de contactos por haber recibido, y cada cliente ve solo los suyos.
        frecuentes(tokenLuis).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void sinTokenNoSeVeNada() throws Exception {
        mockMvc.perform(get("/api/v1/contactos/frecuentes")).andExpect(status().isUnauthorized());
    }
}
