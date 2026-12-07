package com.galileobank.identity.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.identity.TestPrincipals;
import com.galileobank.identity.application.ListDevicesUseCase;
import com.galileobank.identity.application.ListDevicesUseCase.DeviceView;
import com.galileobank.identity.application.LogoutUseCase;
import com.galileobank.identity.application.RevokeDeviceUseCase;
import com.galileobank.identity.domain.DeviceInfo;
import com.galileobank.identity.domain.IdentityErrors;
import com.galileobank.identity.domain.Session;
import io.micrometer.tracing.Tracer;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DispositivosController.class)
// La seguridad se prueba aparte (SeguridadIntegrationTest y SesionesIntegrationTest).
@AutoConfigureMockMvc(addFilters = false)
@Import(DispositivosControllerTest.RelojFijo.class)
class DispositivosControllerTest {

    private static final UUID OWNER = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b");
    private static final UUID ACTUAL = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000f1");
    private static final UUID OTRO = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000f2");
    private static final Instant AHORA = Instant.parse("2026-12-06T15:42:10Z");

    @TestConfiguration
    static class RelojFijo {
        @Bean
        Clock clock() {
            return Clock.fixed(AHORA, ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ListDevicesUseCase list;

    @MockitoBean
    private RevokeDeviceUseCase revoke;

    @MockitoBean
    private LogoutUseCase logout;

    @MockitoBean
    private Tracer tracer;

    private static DeviceView view(UUID id, DeviceInfo device, Instant lastSeen, boolean current) {
        return new DeviceView(Session.open(id, OWNER, device, lastSeen, AHORA.plusSeconds(3600)).seenAt(lastSeen), current);
    }

    @Test
    void listaLosDispositivosConElFormatoDelFront() throws Exception {
        when(list.execute(OWNER, ACTUAL)).thenReturn(List.of(
                view(ACTUAL, new DeviceInfo("Chrome en Android", true), AHORA.minusSeconds(30), true),
                view(OTRO, new DeviceInfo("Edge en Windows", false), Instant.parse("2026-12-04T15:00:00Z"), false)));

        mockMvc.perform(get("/api/v1/dispositivos").principal(TestPrincipals.of(OWNER, ACTUAL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(ACTUAL.toString()))
                .andExpect(jsonPath("$[0].nombre").value("Chrome en Android"))
                .andExpect(jsonPath("$[0].detalle").value("Activo ahora"))
                .andExpect(jsonPath("$[0].actual").value(true))
                .andExpect(jsonPath("$[0].icon").value("phone"))
                .andExpect(jsonPath("$[0].ultimoAcceso").value("2026-12-06T15:41:40Z"))
                .andExpect(jsonPath("$[1].id").value(OTRO.toString()))
                .andExpect(jsonPath("$[1].detalle").value("Hace 2 días"))
                .andExpect(jsonPath("$[1].actual").value(false))
                .andExpect(jsonPath("$[1].icon").value("list"));
    }

    @Test
    void activoAhoraSoloHastaCincoMinutos() throws Exception {
        when(list.execute(OWNER, ACTUAL)).thenReturn(List.of(
                view(ACTUAL, DeviceInfo.UNKNOWN, AHORA.minusSeconds(299), true),
                view(OTRO, DeviceInfo.UNKNOWN, AHORA.minusSeconds(300), false)));

        mockMvc.perform(get("/api/v1/dispositivos").principal(TestPrincipals.of(OWNER, ACTUAL)))
                .andExpect(jsonPath("$[0].detalle").value("Activo ahora"))
                .andExpect(jsonPath("$[1].detalle").value("Hoy"));
    }

    @Test
    void cerrarOtroDispositivoResponde204YUsaClienteYSesionDelToken() throws Exception {
        mockMvc.perform(delete("/api/v1/dispositivos/" + OTRO).principal(TestPrincipals.of(OWNER, ACTUAL)))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(revoke).execute(OWNER, ACTUAL, OTRO);
    }

    @Test
    void lasReglasDeCierreSeTraducenAProblemJson() throws Exception {
        doThrow(IdentityErrors.currentDevice()).when(revoke).execute(any(), any(), org.mockito.ArgumentMatchers.eq(ACTUAL));
        doThrow(IdentityErrors.deviceNotFound()).when(revoke).execute(any(), any(), org.mockito.ArgumentMatchers.eq(OTRO));

        mockMvc.perform(delete("/api/v1/dispositivos/" + ACTUAL).principal(TestPrincipals.of(OWNER, ACTUAL)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("DISPOSITIVO_ACTUAL"));
        mockMvc.perform(delete("/api/v1/dispositivos/" + OTRO).principal(TestPrincipals.of(OWNER, ACTUAL)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DISPOSITIVO_NO_ENCONTRADO"));
    }

    @Test
    void unIdQueNoEsUuidEs400() throws Exception {
        mockMvc.perform(delete("/api/v1/dispositivos/no-es-un-id").principal(TestPrincipals.of(OWNER, ACTUAL)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cerrarSesionResponde204YCierraLaDelToken() throws Exception {
        mockMvc.perform(delete("/api/v1/sesion").principal(TestPrincipals.of(OWNER, ACTUAL)))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(logout).execute(OWNER, ACTUAL);
    }
}
