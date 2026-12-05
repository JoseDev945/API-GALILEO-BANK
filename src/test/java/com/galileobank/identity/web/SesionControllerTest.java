package com.galileobank.identity.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.identity.application.AccessToken;
import com.galileobank.identity.application.LoginCommand;
import com.galileobank.identity.application.LoginUseCase;
import com.galileobank.identity.domain.IdentityErrors;
import io.micrometer.tracing.Tracer;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(SesionController.class)
// La seguridad se prueba aparte (SeguridadIntegrationTest); aquí solo importa el contrato del controlador.
@AutoConfigureMockMvc(addFilters = false)
class SesionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LoginUseCase login;

    @MockitoBean
    private Tracer tracer; // lo necesita el manejador global de errores

    private ResultActions iniciarSesion(String json) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void credencialesCorrectasDevuelven200ConElToken() throws Exception {
        when(login.execute(any())).thenReturn(new AccessToken("el.jwt.firmado", 3600));

        iniciarSesion("{\"usuario\":\"Ana.Morales\",\"clave\":\"Contraseña-123\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("el.jwt.firmado"))
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.expiraEnSegundos").value(3600));

        ArgumentCaptor<LoginCommand> comando = ArgumentCaptor.forClass(LoginCommand.class);
        verify(login).execute(comando.capture());
        // El usuario se normaliza igual que en el registro.
        assertThat(comando.getValue().username()).isEqualTo("ana.morales");
        assertThat(comando.getValue().password()).isEqualTo("Contraseña-123");
    }

    @Test
    void faltanDatosDevuelve400SinLlamarAlCasoDeUso() throws Exception {
        iniciarSesion("{\"usuario\":\"\",\"clave\":\"\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDACION_FALLIDA"));

        verify(login, never()).execute(any());
    }

    @Test
    void credencialesIncorrectasDevuelven401() throws Exception {
        when(login.execute(any())).thenThrow(IdentityErrors.invalidCredentials());

        iniciarSesion("{\"usuario\":\"ana.morales\",\"clave\":\"mala\"}")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("CREDENCIALES_INVALIDAS"))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("mala"))));
    }

    @Test
    void cuentaSinVerificarDevuelve403() throws Exception {
        when(login.execute(any())).thenThrow(IdentityErrors.accountNotVerified());

        iniciarSesion("{\"usuario\":\"ana.morales\",\"clave\":\"Contraseña-123\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CUENTA_NO_VERIFICADA"));
    }

    @Test
    void conDemasiadosIntentosDevuelve429ConRetryAfterYCodigoEstable() throws Exception {
        when(login.execute(any())).thenThrow(IdentityErrors.tooManyLoginAttempts(java.time.Duration.ofSeconds(90)));

        iniciarSesion("{\"usuario\":\"ana.morales\",\"clave\":\"Contraseña-123\"}")
                .andExpect(status().isTooManyRequests())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("Retry-After", "90"))
                .andExpect(jsonPath("$.code").value("DEMASIADOS_INTENTOS_LOGIN"));
    }

    @Test
    void laRespuestaYElToStringNoExponenElToken() {
        assertThat(TokenResponse.from(new AccessToken("secreto.jwt", 60)).toString()).doesNotContain("secreto.jwt");
        assertThat(new LoginRequest("ana", "Contraseña-123").toString()).doesNotContain("Contraseña-123");
    }
}
