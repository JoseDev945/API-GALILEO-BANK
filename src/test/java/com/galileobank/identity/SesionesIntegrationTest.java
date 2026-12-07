package com.galileobank.identity;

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

/** Recorrido real: varios inicios de sesión → lista de dispositivos → cerrar uno, cerrar la propia, cambiar la clave. */
@SpringBootTest
@AutoConfigureMockMvc
class SesionesIntegrationTest {

    private static final String CLAVE = "Contraseña-123";
    private static final String ANDROID =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36";
    private static final String WINDOWS =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36 Edg/126.0.0.0";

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

    private void auth(String ruta, String cuerpo, int estadoEsperado) throws Exception {
        mockMvc.perform(post("/api/v1/auth" + ruta).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().is(estadoEsperado));
    }

    /** Registra y verifica el correo; todavía sin iniciar sesión. */
    private void alta(String usuario, String documento) throws Exception {
        auth("/registro", registro(usuario, documento), 201);
        ArgumentCaptor<String> codigo = ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(eq(new Email(usuario + "@correo.com")), codigo.capture(), any());
        auth("/verificar", "{\"correo\":\"%s@correo.com\",\"codigo\":\"%s\"}".formatted(usuario, codigo.getValue()), 200);
    }

    private String login(String usuario, String clave, String userAgent) throws Exception {
        var request = post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"usuario\":\"%s\",\"clave\":\"%s\"}".formatted(usuario, clave));
        if (userAgent != null) {
            request.header(HttpHeaders.USER_AGENT, userAgent);
        }
        String respuesta = mockMvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(respuesta, "$.token");
    }

    private ResultActions consultar(String ruta, String token) throws Exception {
        return mockMvc.perform(get(ruta).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions borrar(String ruta, String token) throws Exception {
        return mockMvc.perform(delete(ruta).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private String idDelDispositivoActual(String token) throws Exception {
        String lista = consultar("/api/v1/dispositivos", token).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(lista, "$[0].id");
    }

    @Test
    void cadaInicioDeSesionAbreUnDispositivoYLaActualVaPrimera() throws Exception {
        alta("ses.lista", "8-1230-1230");
        String android = login("ses.lista", CLAVE, ANDROID);
        String windows = login("ses.lista", CLAVE, WINDOWS);

        consultar("/api/v1/dispositivos", windows)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].actual").value(true))
                .andExpect(jsonPath("$[0].nombre").value("Edge en Windows"))
                .andExpect(jsonPath("$[0].icon").value("list"))
                .andExpect(jsonPath("$[0].detalle").value("Activo ahora"))
                .andExpect(jsonPath("$[1].actual").value(false))
                .andExpect(jsonPath("$[1].nombre").value("Chrome en Android"))
                .andExpect(jsonPath("$[1].icon").value("phone"));
        consultar("/api/v1/dispositivos", android).andExpect(jsonPath("$[0].nombre").value("Chrome en Android"));
    }

    @Test
    void cerrarOtroDispositivoInvalidaSuTokenAlInstanteYElMioSigue() throws Exception {
        alta("ses.expulsar", "8-1240-1240");
        String android = login("ses.expulsar", CLAVE, ANDROID);
        String windows = login("ses.expulsar", CLAVE, WINDOWS);
        String idAndroid = idDelDispositivoActual(android);

        borrar("/api/v1/dispositivos/" + idAndroid, windows).andExpect(status().isNoContent());

        consultar("/api/v1/dispositivos", android).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("NO_AUTENTICADO"));
        consultar("/api/v1/dispositivos", windows).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        borrar("/api/v1/dispositivos/" + idAndroid, windows) // ya no existe
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("DISPOSITIVO_NO_ENCONTRADO"));
    }

    @Test
    void elDispositivoActualNoSeCierraPorAquiPeroSiPorCerrarSesion() throws Exception {
        alta("ses.salir", "8-1250-1250");
        String token = login("ses.salir", CLAVE, ANDROID);
        String idActual = idDelDispositivoActual(token);

        borrar("/api/v1/dispositivos/" + idActual, token)
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("DISPOSITIVO_ACTUAL"));
        consultar("/api/v1/dispositivos", token).andExpect(status().isOk());

        borrar("/api/v1/sesion", token).andExpect(status().isNoContent());

        consultar("/api/v1/dispositivos", token).andExpect(status().isUnauthorized());
        borrar("/api/v1/sesion", token).andExpect(status().isUnauthorized()); // el token ya no sirve, ni para salir otra vez
        login("ses.salir", CLAVE, ANDROID); // se puede volver a entrar
    }

    @Test
    void unDispositivoAjenoOInexistenteDaLaMismaRespuestaYNoSeCierra() throws Exception {
        alta("ses.ana", "8-1260-1260");
        alta("ses.luis", "8-1270-1270");
        String ana = login("ses.ana", CLAVE, ANDROID);
        String luis = login("ses.luis", CLAVE, WINDOWS);
        String idDeLuis = idDelDispositivoActual(luis);

        borrar("/api/v1/dispositivos/" + idDeLuis, ana)
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("DISPOSITIVO_NO_ENCONTRADO"));
        borrar("/api/v1/dispositivos/0192b1c2-3d4e-7f50-8a6b-ffffffffffff", ana)
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("DISPOSITIVO_NO_ENCONTRADO"));
        consultar("/api/v1/dispositivos", luis).andExpect(status().isOk()); // la de Luis sigue abierta
        consultar("/api/v1/dispositivos", ana).andExpect(jsonPath("$.length()").value(1)); // Ana no ve la de Luis
    }

    @Test
    void cambiarLaClaveCierraLosDemasDispositivosPeroNoElActual() throws Exception {
        alta("ses.clave", "8-1280-1280");
        String android = login("ses.clave", CLAVE, ANDROID);
        String windows = login("ses.clave", CLAVE, WINDOWS);

        mockMvc.perform(post("/api/v1/seguridad/cambiar-clave").header(HttpHeaders.AUTHORIZATION, "Bearer " + windows)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actual\":\"%s\",\"nueva\":\"Nueva-Clave-456\"}".formatted(CLAVE)))
                .andExpect(status().isNoContent());

        consultar("/api/v1/dispositivos", android).andExpect(status().isUnauthorized());
        consultar("/api/v1/dispositivos", windows).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void sinUserAgentElDispositivoEsDesconocido() throws Exception {
        alta("ses.sinua", "8-1290-1290");
        String token = login("ses.sinua", CLAVE, null);

        consultar("/api/v1/dispositivos", token)
                .andExpect(jsonPath("$[0].nombre").value("Dispositivo desconocido"))
                .andExpect(jsonPath("$[0].icon").value("list"));
    }

    @Test
    void sinTokenNoSeVeNiSeCierraNada() throws Exception {
        mockMvc.perform(get("/api/v1/dispositivos")).andExpect(status().isUnauthorized());
        // Una escritura sin token la corta CSRF con 403 antes de llegar a autenticar (ver SecurityConfig).
        mockMvc.perform(delete("/api/v1/sesion")).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/dispositivos/0192b1c2-3d4e-7f50-8a6b-ffffffffffff")).andExpect(status().isForbidden());
    }
}
