package com.galileobank.accounts.web;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.accounts.application.ListAccountsUseCase;
import com.galileobank.accounts.domain.Account;
import com.galileobank.accounts.domain.AccountType;
import com.galileobank.shared.domain.Money;
import io.micrometer.tracing.Tracer;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(CuentasController.class)
// La seguridad se prueba aparte (SeguridadIntegrationTest); aquí solo importa el contrato del controlador.
@AutoConfigureMockMvc(addFilters = false)
class CuentasControllerTest {

    private static final UUID OWNER = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b");
    private static final Instant NOW = Instant.parse("2026-12-04T20:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ListAccountsUseCase listAccounts;

    @MockitoBean
    private Tracer tracer;

    @Test
    void devuelveLosProductosDelClienteDelTokenSinExponerElNumeroCompleto() throws Exception {
        Account ahorros = new Account(UUID.randomUUID(), OWNER, AccountType.AHORROS, "1234564821",
                Money.of("3245.80"), NOW);
        Account tarjeta = new Account(UUID.randomUUID(), OWNER, AccountType.TARJETA, "9999997710",
                Money.of("2800"), NOW);
        when(listAccounts.execute(OWNER)).thenReturn(List.of(ahorros, tarjeta));

        mockMvc.perform(get("/api/v1/cuentas").principal(OWNER::toString))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tipo").value("ahorros"))
                .andExpect(jsonPath("$[0].nombre").value("Cuenta de ahorros"))
                .andExpect(jsonPath("$[0].ultimos4").value("4821"))
                .andExpect(jsonPath("$[0].saldo").value(3245.80))
                .andExpect(jsonPath("$[0].esDisponible").doesNotExist())
                .andExpect(jsonPath("$[1].tipo").value("tarjeta"))
                .andExpect(jsonPath("$[1].ultimos4").value("7710"))
                .andExpect(jsonPath("$[1].esDisponible").value(true))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("1234564821"))));

        verify(listAccounts).execute(OWNER);
    }

    @Test
    void sinClienteAutenticadoDevuelve401() throws Exception {
        mockMvc.perform(get("/api/v1/cuentas"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("NO_AUTENTICADO"));
    }
}
