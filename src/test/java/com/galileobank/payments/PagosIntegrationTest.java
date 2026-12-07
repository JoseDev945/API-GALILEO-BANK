package com.galileobank.payments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.identity.application.VerificationEmailSender;
import com.galileobank.identity.domain.Email;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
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

/** Recorrido real: sesión (identity) → programar, listar y cancelar pagos (payments). */
@SpringBootTest
@AutoConfigureMockMvc
class PagosIntegrationTest {

    private static final String URL = "/api/v1/pagos";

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

    private static String hoyEnPanama(int dias) {
        return LocalDate.now(ZoneId.of("America/Panama")).plusDays(dias).toString();
    }

    private ResultActions programar(String token, String categoria, String monto, String vence) throws Exception {
        return mockMvc.perform(post(URL + "/programados").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"categoriaId":"%s","referencia":"NIS-0045123","monto":%s,"vence":"%s"}"""
                        .formatted(categoria, monto, vence)));
    }

    private ResultActions proximos(String token) throws Exception {
        return mockMvc.perform(get(URL + "/proximos").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    @Test
    void lasCategoriasSonLasSeisDelFront() throws Exception {
        String token = abrirSesion("pagos.cat", "8-1120-1120");

        mockMvc.perform(get(URL + "/categorias").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$[0].nombre").value("Electricidad"))
                .andExpect(jsonPath("$[5].nombre").value("Préstamos"));
    }

    @Test
    void programarListarEnOrdenDeVencimientoYCancelar() throws Exception {
        String token = abrirSesion("pagos.ana", "8-1130-1130");
        proximos(token).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));

        programar(token, "internet-tv", "29.99", hoyEnPanama(20)).andExpect(status().isCreated());
        String creado = programar(token, "electricidad", "38.75", hoyEnPanama(0))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.titulo").value("Electricidad"))
                .andExpect(jsonPath("$.vence").value("Vence hoy"))
                .andExpect(jsonPath("$.monto").value(38.75))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        proximos(token).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].titulo").value("Electricidad")) // vence primero
                .andExpect(jsonPath("$[1].titulo").value("Internet y TV"));

        mockMvc.perform(delete(URL + "/programados/" + (String) JsonPath.read(creado, "$.id"))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        proximos(token).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].titulo").value("Internet y TV"));
    }

    @Test
    void cadaClienteVeYCancelaSoloLoSuyo() throws Exception {
        String tokenAna = abrirSesion("pagos.dueno", "8-1140-1140");
        String tokenLuis = abrirSesion("pagos.otro", "8-1150-1150");
        String creado = programar(tokenAna, "agua", "12.00", hoyEnPanama(5)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String id = JsonPath.read(creado, "$.id");

        proximos(tokenLuis).andExpect(jsonPath("$.length()").value(0));
        String ajeno = mockMvc.perform(delete(URL + "/programados/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenLuis))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PAGO_NO_ENCONTRADO"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String inexistente = mockMvc.perform(delete(URL + "/programados/" + java.util.UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenLuis))
                .andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        // No se puede distinguir «no es tuyo» de «no existe».
        assertThat((String) JsonPath.read(ajeno, "$.detail")).isEqualTo(JsonPath.read(inexistente, "$.detail"));
        proximos(tokenAna).andExpect(jsonPath("$.length()").value(1)); // el de Ana sigue ahí
    }

    @Test
    void lasReglasDeNegocioSeResponden422() throws Exception {
        String token = abrirSesion("pagos.reglas", "8-1160-1160");

        programar(token, "no-existe", "10.00", hoyEnPanama(1))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("CATEGORIA_NO_VALIDA"));
        programar(token, "agua", "10.00", hoyEnPanama(-1))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("FECHA_VENCIMIENTO_INVALIDA"));
        programar(token, "agua", "10.00", hoyEnPanama(400))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("FECHA_VENCIMIENTO_INVALIDA"));
        programar(token, "agua", "0", hoyEnPanama(1)).andExpect(status().isBadRequest());
        proximos(token).andExpect(jsonPath("$.length()").value(0)); // nada se guardó
    }

    @Test
    void sinTokenNoSeVeNiSeProgramaNada() throws Exception {
        mockMvc.perform(get(URL + "/categorias")).andExpect(status().isUnauthorized());
        mockMvc.perform(get(URL + "/proximos")).andExpect(status().isUnauthorized());
        // Una escritura sin token la corta CSRF con 403 antes de llegar a autenticar (ver SecurityConfig).
        mockMvc.perform(post(URL + "/programados").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete(URL + "/programados/" + java.util.UUID.randomUUID())).andExpect(status().isForbidden());
    }
}
