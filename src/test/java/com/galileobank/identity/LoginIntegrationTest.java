package com.galileobank.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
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
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Recorrido real: registrarse, confirmar el correo e iniciar sesión; el JWT debe validar con el decodificador. */
@SpringBootTest
@AutoConfigureMockMvc
class LoginIntegrationTest {

    private static final String USUARIO = "login.flujo";
    private static final String CORREO = USUARIO + "@correo.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private VerificationEmailSender emailSender;

    private ResultActions enviar(String ruta, String json) throws Exception {
        return mockMvc.perform(post("/api/v1/auth" + ruta).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String login(String usuario, String clave) {
        return "{\"usuario\":\"%s\",\"clave\":\"%s\"}".formatted(usuario, clave);
    }

    @Test
    void tras5IntentosFallidosElSextoDevuelve429ConRetryAfterIgualParaCuentaRealOInexistente() throws Exception {
        // H-03: el bloqueo no puede delatar si el usuario existe.
        enviar("/registro", """
                {"nombres":"Ana","apellidos":"Morales","tipoDocumento":"CEDULA","numeroDocumento":"8-700-701",
                 "fechaNacimiento":"1992-03-14","sexo":"FEMENINO","nacionalidad":"Panameña","estadoCivil":"SOLTERO",
                 "ocupacion":"Contadora","correo":"login.limite@correo.com","codigoPais":"+507","celular":"6123-4567",
                 "provincia":"Panamá","distrito":"San Miguelito","direccion":"Calle 50","usuario":"login.limite",
                 "clave":"Contraseña-123"}""").andExpect(status().isCreated());

        String real = bloquear("login.limite");
        String fantasma = bloquear("login.fantasma");

        // El mensaje solo puede variar en los segundos de espera restantes, no según exista el usuario.
        assertThat(sinSegundos(JsonPath.read(real, "$.detail")))
                .isEqualTo(sinSegundos(JsonPath.read(fantasma, "$.detail")));
    }

    private static String sinSegundos(String detalle) {
        return detalle.replaceAll("[0-9]+", "N");
    }

    /** 5 fallos (401) y la 6.ª petición, aunque lleve la clave correcta, recibe 429; devuelve su cuerpo. */
    private String bloquear(String usuario) throws Exception {
        for (int i = 0; i < 5; i++) {
            enviar("/login", login(usuario, "clave-equivocada"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("CREDENCIALES_INVALIDAS"));
        }
        return enviar("/login", login(usuario, "Contraseña-123"))
                .andExpect(status().isTooManyRequests())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("DEMASIADOS_INTENTOS_LOGIN"))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }

    @Test
    void unaCuentaVerificadaIniciaSesionYRecibeUnJwtValido() throws Exception {
        enviar("/registro", """
                {"nombres":"Ana","apellidos":"Morales","tipoDocumento":"CEDULA","numeroDocumento":"8-500-500",
                 "fechaNacimiento":"1992-03-14","sexo":"FEMENINO","nacionalidad":"Panameña","estadoCivil":"SOLTERO",
                 "ocupacion":"Contadora","correo":"%s","codigoPais":"+507","celular":"6123-4567",
                 "provincia":"Panamá","distrito":"San Miguelito","direccion":"Calle 50","usuario":"%s",
                 "clave":"Contraseña-123"}""".formatted(CORREO, USUARIO)).andExpect(status().isCreated());

        // Antes de verificar el correo no puede entrar.
        enviar("/login", login(USUARIO, "Contraseña-123"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CUENTA_NO_VERIFICADA"));

        ArgumentCaptor<String> codigo = ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(eq(new Email(CORREO)), codigo.capture(), any());
        enviar("/verificar", "{\"correo\":\"%s\",\"codigo\":\"%s\"}".formatted(CORREO, codigo.getValue()))
                .andExpect(status().isOk());

        // Usuario en otra capitalización: debe entrar igual.
        String respuesta = enviar("/login", login("Login.Flujo", "Contraseña-123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.expiraEnSegundos").value(3600))
                .andReturn().getResponse().getContentAsString();

        Jwt jwt = jwtDecoder.decode(JsonPath.read(respuesta, "$.token"));
        assertThat(jwt.getSubject()).isNotBlank();

        enviar("/login", login(USUARIO, "otra-clave"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("CREDENCIALES_INVALIDAS"));
        enviar("/login", login("no.existe", "Contraseña-123"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("CREDENCIALES_INVALIDAS"));
    }
}
