package com.galileobank.identity;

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

/** Recorrido real: sesión → ajustes de seguridad → cambio de contraseña → nuevo inicio de sesión → aviso. */
@SpringBootTest
@AutoConfigureMockMvc
class SeguridadAjustesIntegrationTest {

    private static final String CLAVE = "Contraseña-123";
    private static final String URL = "/api/v1/seguridad";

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
                 "clave":"%s"}""".formatted(documento, usuario, usuario, CLAVE);
    }

    private void json(String ruta, String cuerpo, int estadoEsperado) throws Exception {
        mockMvc.perform(post("/api/v1/auth" + ruta).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().is(estadoEsperado));
    }

    private ResultActions login(String usuario, String clave) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"usuario\":\"%s\",\"clave\":\"%s\"}".formatted(usuario, clave)));
    }

    /** Registra, verifica el correo e inicia sesión; devuelve el token. */
    private String abrirSesion(String usuario, String documento) throws Exception {
        json("/registro", registro(usuario, documento), 201);
        ArgumentCaptor<String> codigo = ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(eq(new Email(usuario + "@correo.com")), codigo.capture(), any());
        json("/verificar", "{\"correo\":\"%s@correo.com\",\"codigo\":\"%s\"}".formatted(usuario, codigo.getValue()), 200);
        String respuesta = login(usuario, CLAVE).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(respuesta, "$.token");
    }

    private ResultActions cambiarClave(String token, String actual, String nueva) throws Exception {
        return mockMvc.perform(post(URL + "/cambiar-clave").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"actual\":\"%s\",\"nueva\":\"%s\"}".formatted(actual, nueva)));
    }

    @Test
    void losInterruptoresParteDeLosPredeterminadosYCambianSoloLoEnviado() throws Exception {
        String token = abrirSesion("seg.ajustes", "8-1200-1200");

        mockMvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.biometria").value(true))
                .andExpect(jsonPath("$.dosPasos").value(false))
                .andExpect(jsonPath("$.alertasAcceso").value(true))
                .andExpect(jsonPath("$.ultimoCambioClaveTexto").value("hoy")); // nunca la cambió: vale la fecha de alta

        mockMvc.perform(patch(URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"biometria\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.biometria").value(false))
                .andExpect(jsonPath("$.alertasAcceso").value(true));
        mockMvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(jsonPath("$.biometria").value(false));
    }

    @Test
    void cambiarLaClaveExigeLaActualYDespuesSoloSirveLaNuevaYAvisa() throws Exception {
        String token = abrirSesion("seg.clave", "8-1210-1210");

        cambiarClave(token, "Equivocada-1", "Nueva-Clave-456")
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("CLAVE_ACTUAL_INCORRECTA"));
        cambiarClave(token, CLAVE, CLAVE)
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("CLAVE_NUEVA_IGUAL"));
        login("seg.clave", CLAVE).andExpect(status().isOk()); // nada cambió con los intentos fallidos

        cambiarClave(token, CLAVE, "Nueva-Clave-456").andExpect(status().isNoContent());

        login("seg.clave", CLAVE).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("CREDENCIALES_INVALIDAS"));
        login("seg.clave", "Nueva-Clave-456").andExpect(status().isOk());
        mockMvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(jsonPath("$.ultimoCambioClaveTexto").value("hoy"));
        mockMvc.perform(get("/api/v1/notificaciones").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tipo").value("seguridad"))
                .andExpect(jsonPath("$[0].titulo").value("Contraseña actualizada"));
    }

    @Test
    void sinSerLaClaveLosIntentosSeLimitanYLuegoBloqueanIncluidoElAcierto() throws Exception {
        String token = abrirSesion("seg.limite", "8-1220-1220");

        for (int i = 0; i < 5; i++) {
            cambiarClave(token, "Equivocada-" + i, "Nueva-Clave-456")
                    .andExpect(status().isUnprocessableContent());
        }
        // El sexto intento ya no llega a comparar: ni siquiera con la clave correcta.
        cambiarClave(token, CLAVE, "Nueva-Clave-456")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("DEMASIADOS_INTENTOS_CLAVE"));
        login("seg.limite", CLAVE).andExpect(status().isOk()); // la clave sigue siendo la de antes
    }

    @Test
    void sinTokenNoSeVeNiSeCambiaNada() throws Exception {
        mockMvc.perform(get(URL)).andExpect(status().isUnauthorized());
        // Una escritura sin token la corta CSRF con 403 antes de llegar a autenticar (ver SecurityConfig).
        mockMvc.perform(patch(URL).contentType(MediaType.APPLICATION_JSON).content("{\"dosPasos\":true}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(URL + "/cambiar-clave").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actual\":\"a\",\"nueva\":\"Nueva-Clave-456\"}"))
                .andExpect(status().isForbidden());
    }
}
