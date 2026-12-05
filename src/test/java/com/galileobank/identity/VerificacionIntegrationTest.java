package com.galileobank.identity;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.identity.application.VerificationEmailSender;
import com.galileobank.identity.domain.Email;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Recorrido completo de la verificación con la aplicación real. Cada prueba usa su propio usuario y
 * correo porque los repositorios en memoria se comparten entre pruebas del mismo contexto.
 */
@SpringBootTest
@AutoConfigureMockMvc
class VerificacionIntegrationTest {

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

    private ResultActions enviar(String ruta, String json) throws Exception {
        return mockMvc.perform(post("/api/v1/auth" + ruta).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private void registrar(String usuario, String documento) throws Exception {
        enviar("/registro", registro(usuario, documento)).andExpect(status().isCreated());
    }

    /** El código más reciente enviado a ese correo (el que el cliente leería en su bandeja). */
    private String ultimoCodigo(String usuario) {
        ArgumentCaptor<String> codigo = ArgumentCaptor.forClass(String.class);
        verify(emailSender, atLeastOnce()).send(eq(new Email(usuario + "@correo.com")), codigo.capture(), any());
        List<String> enviados = codigo.getAllValues();
        return enviados.get(enviados.size() - 1);
    }

    private static String verificar(String usuario, String codigo) {
        return "{\"correo\":\"%s@correo.com\",\"codigo\":\"%s\"}".formatted(usuario, codigo);
    }

    private static String otroCodigo(String codigo) {
        return codigo.equals("000000") ? "999999" : "000000";
    }

    @Test
    void registrarYVerificarConElCodigoRecibidoActivaLaCuenta() throws Exception {
        registrar("flujo.ok", "8-200-200");

        enviar("/verificar", verificar("flujo.ok", ultimoCodigo("flujo.ok")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario").value("flujo.ok"))
                .andExpect(jsonPath("$.estado").value("ACTIVA"));

        // El código se consumió: usarlo otra vez ya no sirve.
        enviar("/verificar", verificar("flujo.ok", ultimoCodigo("flujo.ok")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CODIGO_INVALIDO"));
    }

    @Test
    void cincoCodigosIncorrectosBloqueanElCodigoAunqueDespuesSeaElCorrecto() throws Exception {
        registrar("flujo.bloqueo", "8-300-300");
        String correcto = ultimoCodigo("flujo.bloqueo");
        String malo = otroCodigo(correcto);

        for (int i = 0; i < 5; i++) {
            enviar("/verificar", verificar("flujo.bloqueo", malo))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("CODIGO_INVALIDO"));
        }

        enviar("/verificar", verificar("flujo.bloqueo", correcto))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CODIGO_BLOQUEADO"));
    }

    @Test
    void verificarConUnCorreoPendienteYUnoInexistenteDevuelveElMismoCuerpoCompleto() throws Exception {
        // H-01: se compara el cuerpo entero (detail incluido), no solo el code.
        registrar("flujo.enumera", "8-600-600");
        String malo = otroCodigo(ultimoCodigo("flujo.enumera"));

        String conPendiente = enviar("/verificar", verificar("flujo.enumera", malo))
                .andExpect(status().isUnprocessableContent())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        String inexistente = enviar("/verificar", verificar("flujo.no.existe", malo))
                .andExpect(status().isUnprocessableContent())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

        org.assertj.core.api.Assertions.assertThat(detalleDe(conPendiente)).isEqualTo(detalleDe(inexistente));
    }

    /** El mensaje del problem+json; el resto del cuerpo (instance, traceId) puede variar por petición. */
    private static String detalleDe(String json) {
        return com.jayway.jsonpath.JsonPath.read(json, "$.detail");
    }

    @Test
    void reenviarAntesDeLaEsperaDevuelve429ConRetryAfter() throws Exception {
        registrar("flujo.reenvio", "8-400-400");

        enviar("/reenviar-codigo", "{\"correo\":\"flujo.reenvio@correo.com\"}")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("REENVIO_MUY_PRONTO"))
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void reenviarAUnCorreoDesconocidoRespondeIgualQueSiExistieraSinEnviarNada() throws Exception {
        enviar("/reenviar-codigo", "{\"correo\":\"fantasma@correo.com\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reenvioEnSegundos").value(60));

        org.mockito.Mockito.verify(emailSender, org.mockito.Mockito.never())
                .send(eq(new Email("fantasma@correo.com")), any(), any(Duration.class));
    }
}
