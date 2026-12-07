package com.galileobank.notifications.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.notifications.application.ListNotificationsUseCase;
import com.galileobank.notifications.application.MarkAllNotificationsReadUseCase;
import com.galileobank.notifications.application.MarkNotificationReadUseCase;
import com.galileobank.notifications.application.NotificationPrefsUseCases;
import com.galileobank.notifications.domain.Notification;
import com.galileobank.notifications.domain.NotificationPrefs;
import com.galileobank.notifications.domain.NotificationType;
import com.galileobank.notifications.domain.NotificationErrors;
import com.galileobank.notifications.domain.PrefsChange;
import io.micrometer.tracing.Tracer;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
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

@WebMvcTest(NotificacionesController.class)
// La seguridad se prueba aparte (SeguridadIntegrationTest); aquí solo importa el contrato del controlador.
@AutoConfigureMockMvc(addFilters = false)
@Import(NotificacionesControllerTest.RelojFijo.class)
class NotificacionesControllerTest {

    private static final UUID OWNER = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b");
    private static final UUID ID = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000d1");
    private static final String URL = "/api/v1/notificaciones";

    @TestConfiguration
    static class RelojFijo {
        @Bean
        Clock clock() {
            // Domingo 6 de diciembre de 2026, 10:42 en Panamá.
            return Clock.fixed(Instant.parse("2026-12-06T15:42:10Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ListNotificationsUseCase list;

    @MockitoBean
    private MarkNotificationReadUseCase markRead;

    @MockitoBean
    private MarkAllNotificationsReadUseCase markAll;

    @MockitoBean
    private NotificationPrefsUseCases prefs;

    @MockitoBean
    private Tracer tracer;

    private static Notification notification(boolean read) {
        Notification n = Notification.unread(ID, OWNER, NotificationType.MOVIMIENTO, "Dinero recibido",
                "Transferencia recibida · +$1,250.00", Instant.parse("2026-12-06T15:42:10Z"));
        return read ? n.markRead() : n;
    }

    private ResultActions patchJson(String url, String json) throws Exception {
        return mockMvc.perform(patch(url).contentType(MediaType.APPLICATION_JSON).content(json).principal(OWNER::toString));
    }

    @Test
    void listaLasDelClienteDelTokenConGrupoYHoraDePanama() throws Exception {
        when(list.execute(OWNER)).thenReturn(List.of(notification(false)));

        mockMvc.perform(get(URL).principal(OWNER::toString))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(ID.toString()))
                .andExpect(jsonPath("$[0].tipo").value("movimiento"))
                .andExpect(jsonPath("$[0].titulo").value("Dinero recibido"))
                .andExpect(jsonPath("$[0].detalle").value("Transferencia recibida · +$1,250.00"))
                .andExpect(jsonPath("$[0].hora").value("10:42"))
                .andExpect(jsonPath("$[0].grupo").value("Hoy"))
                .andExpect(jsonPath("$[0].leida").value(false))
                .andExpect(jsonPath("$[0].fecha").value("2026-12-06T15:42:10Z"));
    }

    @Test
    void sinNotificacionesDevuelveUnaListaVacia() throws Exception {
        when(list.execute(OWNER)).thenReturn(List.of());

        mockMvc.perform(get(URL).principal(OWNER::toString))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void marcarLeidaDevuelveLaNotificacionActualizada() throws Exception {
        when(markRead.execute(OWNER, ID)).thenReturn(notification(true));

        patchJson(URL + "/" + ID + "/leida", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leida").value(true));
    }

    @Test
    void unaAjenaOInexistenteEs404ConSuCodigo() throws Exception {
        when(markRead.execute(OWNER, ID)).thenThrow(NotificationErrors.notFound());

        patchJson(URL + "/" + ID + "/leida", "")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOTIFICACION_NO_ENCONTRADA"));
    }

    @Test
    void unIdQueNoEsUuidEs400() throws Exception {
        patchJson(URL + "/no-es-uuid/leida", "").andExpect(status().isBadRequest());
    }

    @Test
    void marcarTodasLeidasResponde204() throws Exception {
        patchJson(URL + "/leidas", "").andExpect(status().isNoContent());

        verify(markAll).execute(OWNER);
    }

    @Test
    void consultaLasPreferenciasDelCliente() throws Exception {
        when(prefs.get(OWNER)).thenReturn(NotificationPrefs.defaults());

        mockMvc.perform(get(URL + "/preferencias").principal(OWNER::toString))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.push").value(true))
                .andExpect(jsonPath("$.correo").value(true))
                .andExpect(jsonPath("$.sms").value(false))
                .andExpect(jsonPath("$.movimientos").value(true))
                .andExpect(jsonPath("$.pagos").value(true))
                .andExpect(jsonPath("$.seguridad").value(true))
                .andExpect(jsonPath("$.promociones").value(false));
    }

    @Test
    void cambiaSoloLosInterruptoresEnviados() throws Exception {
        when(prefs.update(any(), any())).thenReturn(
                NotificationPrefs.defaults().with(new PrefsChange(null, null, true, null, null, null, null)));

        patchJson(URL + "/preferencias", "{\"sms\":true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sms").value(true));

        ArgumentCaptor<PrefsChange> change = ArgumentCaptor.forClass(PrefsChange.class);
        verify(prefs).update(org.mockito.ArgumentMatchers.eq(OWNER), change.capture());
        org.assertj.core.api.Assertions.assertThat(change.getValue())
                .isEqualTo(new PrefsChange(null, null, true, null, null, null, null));
    }

    @Test
    void uncuerpoVacioOConValoresQueNoSonBooleanosEs400() throws Exception {
        patchJson(URL + "/preferencias", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDACION_FALLIDA"));
        patchJson(URL + "/preferencias", "{\"sms\":\"quizá\"}").andExpect(status().isBadRequest());
        patchJson(URL + "/preferencias", "").andExpect(status().isBadRequest());
    }
}
