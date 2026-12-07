package com.galileobank.movements.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.movements.application.ListMovementsUseCase;
import com.galileobank.movements.domain.Movement;
import com.galileobank.movements.domain.MovementFilter;
import com.galileobank.shared.domain.Money;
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

@WebMvcTest(MovimientosController.class)
// La seguridad se prueba aparte (SeguridadIntegrationTest); aquí solo importa el contrato del controlador.
@AutoConfigureMockMvc(addFilters = false)
@Import(MovimientosControllerTest.RelojFijo.class)
class MovimientosControllerTest {

    private static final UUID OWNER = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b");
    private static final UUID ACCOUNT = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-000000000001");
    private static final Instant NOW = Instant.parse("2026-12-06T15:42:10Z");

    @TestConfiguration
    static class RelojFijo {
        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ListMovementsUseCase listMovements;

    @MockitoBean
    private Tracer tracer;

    private static Movement movement(String title, String category, String amount, String at) {
        return new Movement(UUID.randomUUID(), OWNER, ACCOUNT, title, category, Money.of(amount), Instant.parse(at));
    }

    @Test
    void devuelveLosMovimientosDelClienteDelTokenConElContratoDelFront() throws Exception {
        Movement gasto = movement("Compra en supermercado", "Débito", "-54.20", "2026-12-06T15:00:00Z");
        Movement ingreso = movement("Depósito de salario", "Ingreso", "1250", "2026-12-05T20:00:00Z");
        Movement viejo = movement("Retiro en cajero", "Efectivo", "-80", "2026-12-01T15:00:00Z");
        when(listMovements.execute(OWNER, null, null)).thenReturn(List.of(gasto, ingreso, viejo));

        mockMvc.perform(get("/api/v1/movimientos").principal(OWNER::toString))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(gasto.id().toString()))
                .andExpect(jsonPath("$[0].titulo").value("Compra en supermercado"))
                .andExpect(jsonPath("$[0].categoria").value("Débito"))
                .andExpect(jsonPath("$[0].monto").value(-54.20))
                .andExpect(jsonPath("$[0].grupo").value("Hoy"))
                .andExpect(jsonPath("$[0].cuentaId").value(ACCOUNT.toString()))
                .andExpect(jsonPath("$[0].fecha").value("2026-12-06T15:00:00Z"))
                .andExpect(jsonPath("$[1].monto").value(1250.00))
                .andExpect(jsonPath("$[1].grupo").value("Ayer"))
                .andExpect(jsonPath("$[2].grupo").value("1 de diciembre"))
                // El id del cliente nunca sale en la respuesta.
                .andExpect(content().string(not(containsString(OWNER.toString()))));

        verify(listMovements).execute(OWNER, null, null);
    }

    @Test
    void pasaLaCuentaYElFiltroAlCasoDeUsoSinImportarMayusculas() throws Exception {
        when(listMovements.execute(OWNER, ACCOUNT, MovementFilter.GASTOS)).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/movimientos")
                        .param("cuentaId", ACCOUNT.toString()).param("filtro", "Gastos")
                        .principal(OWNER::toString))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        verify(listMovements).execute(OWNER, ACCOUNT, MovementFilter.GASTOS);
    }

    @Test
    void unFiltroDesconocidoOUnaCuentaQueNoEsUnIdDevuelven400() throws Exception {
        mockMvc.perform(get("/api/v1/movimientos").param("filtro", "todo-lo-demas").principal(OWNER::toString))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/movimientos").param("cuentaId", "no-es-un-id").principal(OWNER::toString))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(listMovements);
    }

    @Test
    void sinClienteAutenticadoDevuelve401() throws Exception {
        mockMvc.perform(get("/api/v1/movimientos"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("NO_AUTENTICADO"));

        verifyNoInteractions(listMovements);
    }
}
