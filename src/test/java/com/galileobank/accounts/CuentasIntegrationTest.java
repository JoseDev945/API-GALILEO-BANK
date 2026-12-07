package com.galileobank.accounts;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.identity.application.VerificationEmailSender;
import com.galileobank.identity.domain.Email;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Recorrido real entre módulos: al verificar el correo (identity) se abre la cuenta de ahorros
 * (accounts) por el evento, y cada cliente ve solo lo suyo con su token.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CuentasIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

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

    @Test
    void alVerificarseElClienteTieneSuCuentaDeAhorrosConSaldoCero() throws Exception {
        String token = abrirSesion("cuentas.ana", "8-900-900");

        mockMvc.perform(get("/api/v1/cuentas").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].tipo").value("ahorros"))
                .andExpect(jsonPath("$[0].saldo").value(0.0))
                .andExpect(jsonPath("$[0].ultimos4").value(org.hamcrest.Matchers.matchesPattern("[0-9]{4}")));
    }

    @Test
    void cadaClienteVeSoloSusProductosYSinTokenNoSeVeNada() throws Exception {
        String tokenAna = abrirSesion("cuentas.uno", "8-700-700");
        String tokenLuis = abrirSesion("cuentas.dos", "8-800-800");

        String deAna = mockMvc.perform(get("/api/v1/cuentas").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAna))
                .andReturn().getResponse().getContentAsString();
        String deLuis = mockMvc.perform(get("/api/v1/cuentas").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenLuis))
                .andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat((String) JsonPath.read(deAna, "$[0].id"))
                .isNotEqualTo(JsonPath.read(deLuis, "$[0].id"));
        org.assertj.core.api.Assertions.assertThat((Integer) JsonPath.read(deLuis, "$.length()")).isEqualTo(1);

        mockMvc.perform(get("/api/v1/cuentas")).andExpect(status().isUnauthorized());
    }
}
