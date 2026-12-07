package com.galileobank.cards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
import org.springframework.test.web.servlet.ResultActions;

/**
 * Recorrido real entre módulos: al verificar el correo (identity) se emite la tarjeta de débito (cards) con el
 * nombre del cliente, y cada cliente ve y configura solo las suyas con su token.
 */
@SpringBootTest
@AutoConfigureMockMvc
class TarjetasIntegrationTest {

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

    private String tarjetas(String token) throws Exception {
        return mockMvc.perform(get("/api/v1/tarjetas").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private ResultActions patchear(String token, String id, String cuerpo) throws Exception {
        return mockMvc.perform(patch("/api/v1/tarjetas/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    @Test
    void alVerificarseElClienteTieneSuTarjetaDeDebitoConSuNombre() throws Exception {
        String token = abrirSesion("tarjetas.ana", "8-1010-1010");

        String respuesta = tarjetas(token);

        assertThat((Integer) JsonPath.read(respuesta, "$.length()")).isEqualTo(1);
        assertThat((String) JsonPath.read(respuesta, "$[0].tipo")).isEqualTo("debito");
        assertThat((String) JsonPath.read(respuesta, "$[0].red")).isEqualTo("VISA");
        assertThat((String) JsonPath.read(respuesta, "$[0].titular")).isEqualTo("ANA MORALES");
        assertThat((String) JsonPath.read(respuesta, "$[0].ultimos4")).matches("\\d{4}");
        assertThat((String) JsonPath.read(respuesta, "$[0].vence")).matches("\\d{2}/\\d{2}");
        assertThat((Boolean) JsonPath.read(respuesta, "$[0].bloqueada")).isFalse();
        assertThat((Boolean) JsonPath.read(respuesta, "$[0].comprasEnLinea")).isTrue();
        assertThat((Boolean) JsonPath.read(respuesta, "$[0].internacional")).isFalse();
    }

    @Test
    void elClienteBloqueaYConfiguraSuTarjetaYNadieTocaLaDeOtro() throws Exception {
        String tokenAna = abrirSesion("tarjetas.uno", "8-1020-1020");
        String tokenLuis = abrirSesion("tarjetas.dos", "8-1030-1030");
        String idAna = JsonPath.read(tarjetas(tokenAna), "$[0].id");

        patchear(tokenAna, idAna, "{\"bloqueada\":true,\"internacional\":true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bloqueada").value(true))
                .andExpect(jsonPath("$.internacional").value(true))
                .andExpect(jsonPath("$.comprasEnLinea").value(true)); // no se envió: queda como estaba

        // Persiste, y desbloquear no toca lo demás.
        assertThat((Boolean) JsonPath.read(tarjetas(tokenAna), "$[0].bloqueada")).isTrue();
        patchear(tokenAna, idAna, "{\"bloqueada\":false}").andExpect(jsonPath("$.internacional").value(true));

        // Luis no puede tocar la tarjeta de Ana, y el error es idéntico al de una tarjeta inexistente.
        String ajena = patchear(tokenLuis, idAna, "{\"bloqueada\":true}").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TARJETA_NO_ENCONTRADA")).andReturn().getResponse().getContentAsString();
        String inexistente = patchear(tokenLuis, "0192b1c2-3d4e-7f50-8a6b-000000000fff", "{\"bloqueada\":true}")
                .andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString();
        assertThat((String) JsonPath.read(ajena, "$.detail")).isEqualTo(JsonPath.read(inexistente, "$.detail"));
        assertThat((Boolean) JsonPath.read(tarjetas(tokenAna), "$[0].bloqueada")).isFalse();
        assertThat(tarjetas(tokenLuis)).doesNotContain(idAna);
    }

    @Test
    void sinTokenNoSeVeNiSeCambiaNada() throws Exception {
        mockMvc.perform(get("/api/v1/tarjetas")).andExpect(status().isUnauthorized());
        // Una escritura sin token la corta CSRF con 403 (ver SecurityConfig).
        mockMvc.perform(patch("/api/v1/tarjetas/0192b1c2-3d4e-7f50-8a6b-000000000fff")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"bloqueada\":true}"))
                .andExpect(status().isForbidden());
    }
}
