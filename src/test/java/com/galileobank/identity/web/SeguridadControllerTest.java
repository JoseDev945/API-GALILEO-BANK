package com.galileobank.identity.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.identity.application.ChangePasswordUseCase;
import com.galileobank.identity.application.GetSecurityUseCase;
import com.galileobank.identity.application.UpdateSecuritySettingsUseCase;
import com.galileobank.identity.domain.IdentityErrors;
import com.galileobank.identity.domain.SecurityChange;
import com.galileobank.identity.domain.SecuritySettings;
import com.galileobank.identity.TestPrincipals;
import io.micrometer.tracing.Tracer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(SeguridadController.class)
// La seguridad se prueba aparte (SeguridadIntegrationTest); aquí solo importa el contrato del controlador.
@AutoConfigureMockMvc(addFilters = false)
@Import(SeguridadControllerTest.RelojFijo.class)
class SeguridadControllerTest {

    private static final UUID OWNER = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b");
    private static final UUID SESSION = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000f1");
    private static final String URL = "/api/v1/seguridad";
    private static final Instant ULTIMO = Instant.parse("2026-09-06T15:00:00Z");

    @TestConfiguration
    static class RelojFijo {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-06T15:42:10Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GetSecurityUseCase get;

    @MockitoBean
    private UpdateSecuritySettingsUseCase update;

    @MockitoBean
    private ChangePasswordUseCase changePassword;

    @MockitoBean
    private Tracer tracer;

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request, String json)
            throws Exception {
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(json).principal(TestPrincipals.of(OWNER, SESSION)));
    }

    @Test
    void consultaLosInterruptoresYElUltimoCambioDeClave() throws Exception {
        when(get.execute(OWNER)).thenReturn(new GetSecurityUseCase.View(SecuritySettings.defaults(), ULTIMO));

        mockMvc.perform(get(URL).principal(TestPrincipals.of(OWNER, SESSION)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.biometria").value(true))
                .andExpect(jsonPath("$.dosPasos").value(false))
                .andExpect(jsonPath("$.alertasAcceso").value(true))
                .andExpect(jsonPath("$.ultimoCambioClave").value("2026-09-06T15:00:00Z"))
                .andExpect(jsonPath("$.ultimoCambioClaveTexto").value("hace 3 meses"));
    }

    @Test
    void cambiaSoloLosInterruptoresEnviadosYDevuelveTodo() throws Exception {
        when(update.execute(eq(OWNER), any())).thenReturn(new SecuritySettings(true, true, true));
        when(get.execute(OWNER)).thenReturn(new GetSecurityUseCase.View(new SecuritySettings(true, true, true), ULTIMO));

        send(patch(URL), "{\"dosPasos\":true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dosPasos").value(true))
                .andExpect(jsonPath("$.ultimoCambioClaveTexto").value("hace 3 meses"));

        ArgumentCaptor<SecurityChange> change = ArgumentCaptor.forClass(SecurityChange.class);
        verify(update).execute(eq(OWNER), change.capture());
        assertThat(change.getValue()).isEqualTo(new SecurityChange(null, true, null));
    }

    @Test
    void unPatchVacioOConValoresInvalidosEs400() throws Exception {
        send(patch(URL), "{}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDACION_FALLIDA"));
        send(patch(URL), "{\"dosPasos\":\"quizá\"}").andExpect(status().isBadRequest());
        send(patch(URL), "").andExpect(status().isBadRequest());
    }

    @Test
    void cambiarLaClaveResponde204YUsaElClienteDelToken() throws Exception {
        send(post(URL + "/cambiar-clave"), "{\"actual\":\"Actual-123\",\"nueva\":\"Nueva-12345\"}")
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(changePassword).execute(OWNER, SESSION, "Actual-123", "Nueva-12345");
    }

    @Test
    void lasReglasDeCambioDeClaveSeTraducenAProblemJson() throws Exception {
        doThrow(IdentityErrors.wrongCurrentPassword()).when(changePassword).execute(any(), any(), eq("mala"), any());
        doThrow(IdentityErrors.tooManyPasswordAttempts(Duration.ofSeconds(30))).when(changePassword)
                .execute(any(), any(), eq("bloqueada"), any());

        send(post(URL + "/cambiar-clave"), "{\"actual\":\"mala\",\"nueva\":\"Nueva-12345\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CLAVE_ACTUAL_INCORRECTA"));
        send(post(URL + "/cambiar-clave"), "{\"actual\":\"bloqueada\",\"nueva\":\"Nueva-12345\"}")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("DEMASIADOS_INTENTOS_CLAVE"));
    }

    @Test
    void datosInvalidosDeCambioDeClaveSon400SinFiltrarLasClaves() throws Exception {
        for (String json : new String[] {
            "{}", "{\"actual\":\"\",\"nueva\":\"Nueva-12345\"}", "{\"actual\":\"x\",\"nueva\":\"corta\"}",
            "{\"actual\":\"x\",\"nueva\":\"" + "n".repeat(65) + "\"}", "{\"actual\":\"" + "a".repeat(65) + "\",\"nueva\":\"Nueva-12345\"}"}) {
            String body = send(post(URL + "/cambiar-clave"), json).andExpect(status().isBadRequest())
                    .andReturn().getResponse().getContentAsString();
            assertThat(body).doesNotContain("Nueva-12345").doesNotContain("nnnnnnnn");
        }
        assertThat(new CambiarClaveRequest("secreta", "otra-secreta").toString()).doesNotContain("secreta");
    }
}
